package com.carhud.speedtrap

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

data class SpeedTrapData(
    val speedLimit: Int,
    val distanceMeters: Int,
    val currentSpeed: Int,
    val camType: String,
    val rawText: String = "",
    val isIntervalSpeedTrap: Boolean = false, // 方案三：是否為區間測速
    val intervalAverageSpeed: Int = 0,       // 方案三：區間目前平均時速
    val intervalSafePassSpeed: Int = 0,      // 方案三：安全通過建議時速 (反推維持時速)
    val isSpeedTrapAlive: Boolean = true     // 方案一：神盾後台存活狀態
)

class SpeedTrapListenerService : NotificationListenerService() {

    companion object {
        const val TAG = "SpeedTrapListener"
        const val SPEEDTRAP_PACKAGE = "com.locallife.speedtrap"

        // 服務是否成功連線至系統
        @Volatile
        var isConnected: Boolean = false

        // 記錄最近一次接收到通知的時間戳記（供保活與運行偵測判定）
        @Volatile
        var lastNotificationTimeMillis: Long = 0L

        // 記錄最近一次接收到的除錯資訊
        @Volatile
        var lastNotificationTime: String = "尚未收到任何通知"
        @Volatile
        var lastPackageName: String = "無"
        @Volatile
        var lastRawText: String = "無"

        // 最新快取的測速資料 (初始速限為 0，無相機訊號時顯示 --，不鎖定 60)
        @Volatile
        var latestData: SpeedTrapData = SpeedTrapData(
            speedLimit = 0,
            distanceMeters = 0,
            currentSpeed = 0,
            camType = "🟢 服務就緒，等待測速訊號"
        )

        // 保存當前連線中的 Listener 實例
        var currentInstance: SpeedTrapListenerService? = null

        // 供 Activity / Overlay 註冊回呼 (支援多觀察者模式防護)
        var onDataUpdated: ((SpeedTrapData) -> Unit)? = null
        var onDebugInfoUpdated: (() -> Unit)? = null

        private val dataListeners = java.util.concurrent.CopyOnWriteArrayList<(SpeedTrapData) -> Unit>()

        fun addDataListener(listener: (SpeedTrapData) -> Unit) {
            if (!dataListeners.contains(listener)) dataListeners.add(listener)
        }

        fun removeDataListener(listener: (SpeedTrapData) -> Unit) {
            dataListeners.remove(listener)
        }

        fun dispatchDataUpdated(data: SpeedTrapData) {
            onDataUpdated?.invoke(data)
            dataListeners.forEach {
                try { it.invoke(data) } catch (e: Exception) { Log.w(TAG, "listener error: ${e.message}") }
            }
        }

        // 預先編譯正則表達式，節省高頻通知解析 CPU 與 GC 負荷
        private val PATTERN_DECIMAL_KM = Pattern.compile("(\\d+\\.\\d+)\\s*(?:公里|km)", Pattern.CASE_INSENSITIVE)
        private val PATTERN_PREFIX_KM = Pattern.compile("(?:前方|距離|距|剩餘)\\s*(\\d+)\\s*(?:公里|km)", Pattern.CASE_INSENSITIVE)
        private val PATTERN_METERS = Pattern.compile("(\\d+)\\s*(?:公尺|米)", Pattern.CASE_INSENSITIVE)
        private val PATTERN_METERS_STANDALONE = Pattern.compile("(?<!(?:km|kp)/)\\b(\\d{2,4})\\s*m\\b", Pattern.CASE_INSENSITIVE)
        private val PATTERN_SPEED = Pattern.compile("(?:目前時速|目前車速|目前速度|行車速度|即時時速|車速|速度|時速|目前)\\s*[:：=]?\\s*(\\d{1,3})")
        private val PATTERN_SPEED_UNIT = Pattern.compile("(?:^|[\\s,;|(])(\\d{1,3})\\s*(?:km/h|kph|公里/小時|公里/h)", Pattern.CASE_INSENSITIVE)
        private val PATTERN_EXPLICIT_LIMIT = Pattern.compile("(?:限速|速限|限制時速|速限值|時速限制|最高速限|道路速限|法定速限|速限為|限速為)\\s*[:：=]?\\s*(\\d{2,3})")
        private val PATTERN_CAM_FOLLOWED_LIMIT = Pattern.compile("(?:固定測速|固定照相|固定式|區間測速|區間起點|區間終點|流動測速|流動照相|科技執法|違規取締|測速照相|測速|照相)\\s*[:：=\\s-]*[\\[(（]?\\s*(\\d{2,3})\\s*(?:公里|km/h|km|kph)?[\\])）]?")
        private val PATTERN_BRACKET_LIMIT = Pattern.compile("[\\[(（]\\s*(\\d{2,3})\\s*(?:公里|km/h|kph)?[\\])）]\\s*(?:固定|測速|照相|區間|科技執法|流動)")
        private val PATTERN_KM_UNIT = Pattern.compile("(\\d{2,3})\\s*(?:公里|km/h|kph)", Pattern.CASE_INSENSITIVE)
        // 方案三：區間測速平均時速正則 (如: "均速: 72", "均速 65km/h", "平均時速 80", "區間均速 75")
        private val PATTERN_INTERVAL_AVG = Pattern.compile("(?:均速|平均時速|平均速度|區間均速|平均)\\s*[:：=]?\\s*(\\d{1,3})")

        /**
         * 判定神盾是否已在運行中（多維度檢查：5分鐘內通知心跳、作用中常駐狀態列通知）
         */
        fun isSpeedTrapActive(context: Context): Boolean {
            val now = System.currentTimeMillis()
            // 1. 若 5 分鐘內曾收到神盾通知，判定為背景運行中
            if (lastNotificationTimeMillis > 0 && (now - lastNotificationTimeMillis) < 300_000L) {
                return true
            }

            // 2. 檢查作用中狀態列通知
            val instance = currentInstance
            if (isConnected && instance != null) {
                try {
                    val active = instance.activeNotifications
                    if (active != null) {
                        for (sbn in active) {
                            if (sbn != null && instance.isSpeedTrapPackage(sbn.packageName)) {
                                return true
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "檢查作用中通知失敗: ${e.message}")
                }
            }
            return false
        }

        /**
         * 檢查車機是否安裝了神盾測速照相 (支援模糊比對與自訂綁定)
         */
        fun checkSpeedTrapInstalled(context: Context): Boolean {
            return SpeedTrapAutoLauncher.findSpeedTrapPackage(context) != null
        }

        /**
         * 強制重新連線 NotificationListenerService
         */
        fun forceRebind(context: Context) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val comp = ComponentName(context, SpeedTrapListenerService::class.java)
                    NotificationListenerService.requestRebind(comp)
                    Log.d(TAG, "已透過 requestRebind 觸發 NotificationListener 安全重連")
                }
            } catch (e: Exception) {
                Log.e(TAG, "forceRebind 失敗: ${e.message}")
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
        currentInstance = this
        Log.i(TAG, "✓ NotificationListenerService 成功連線！")

        // 服務啟動時同步啟用高頻 GPS 測速引擎
        GpsSpeedManager.startListening(applicationContext)

        // 核心：連線時自動確保 HUD 懸浮球常駐
        TopHudOverlayService.startIfEnabled(applicationContext)

        // 方案一：啟動神盾後台防殺與靜默守護看門狗 (每 30 秒巡檢)
        speedTrapGuardHandler.removeCallbacks(speedTrapGuardRunnable)
        speedTrapGuardHandler.postDelayed(speedTrapGuardRunnable, 30_000L)

        // 核心亮點：立即掃描當前系統作用中通知（若神盾已在背景執行，立即解析無需等待新事件）
        try {
            activeNotifications?.forEach { sbn ->
                if (sbn != null && isSpeedTrapPackage(sbn.packageName)) {
                    processSpeedTrapNotification(sbn)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "讀取既有作用中通知失敗: ${e.message}")
        }

        onDebugInfoUpdated?.invoke()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isConnected = false
        currentInstance = null
        speedTrapGuardHandler.removeCallbacks(speedTrapGuardRunnable)
        Log.w(TAG, "⚠ NotificationListenerService 已斷線！")
        onDebugInfoUpdated?.invoke()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            requestRebind(ComponentName(this, SpeedTrapListenerService::class.java))
        }
    }

    override fun onDestroy() {
        speedTrapGuardHandler.removeCallbacks(speedTrapGuardRunnable)
        super.onDestroy()
    }

    // 方案一：神盾後台防殺與靜默守護機制 (SpeedTrap Keep-Alive Daemon)
    private val speedTrapGuardHandler = Handler(Looper.getMainLooper())
    private val speedTrapGuardRunnable = object : Runnable {
        override fun run() {
            checkSpeedTrapHealthAndAutoHeal()
            speedTrapGuardHandler.postDelayed(this, 30_000L) // 每 30 秒巡檢一次
        }
    }

    private fun checkSpeedTrapHealthAndAutoHeal() {
        val prefs = getSharedPreferences(BootReceiver.PREF_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, true)) {
            return
        }
        val now = System.currentTimeMillis()
        val currentSpeed = GpsSpeedManager.currentGpsSpeed
        // 車速 >= 20 km/h 且超過 3 分鐘 (180s) 完全未收到神盾通知，代表神盾已在背景被砍或凍結
        if (currentSpeed >= 20 && lastNotificationTimeMillis > 0L && (now - lastNotificationTimeMillis) > 180_000L) {
            Log.w(TAG, "⚠️ [方案一] 偵測到車輛行駛中 (${currentSpeed} km/h) 且神盾已 >3分鐘 無通知！自動拉活...")
            val alertData = latestData.copy(
                isSpeedTrapAlive = false,
                camType = "⚠️ 神盾離線·自動拉活中"
            )
            latestData = alertData
            dispatchDataUpdated(alertData)

            SpeedTrapAutoLauncher.startSpeedTrapIfNeeded(
                context = applicationContext,
                bringHomeToFront = true,
                forceLaunch = true
            )
            lastNotificationTimeMillis = now - 60_000L // 保留緩衝避免連續重複拉起
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        if (!isSpeedTrapPackage(sbn.packageName)) return
        // 核心保活：收到神盾測速通知時，若 HUD 懸浮球未啟動，自動拉起常駐
        TopHudOverlayService.startIfEnabled(applicationContext)
        processSpeedTrapNotification(sbn)
    }

    fun isSpeedTrapPackage(pkgName: String?): Boolean {
        if (pkgName.isNullOrEmpty()) return false
        val prefs = getSharedPreferences("carhud_prefs", Context.MODE_PRIVATE)
        val customPkg = prefs.getString(SpeedTrapAutoLauncher.KEY_CUSTOM_SPEEDTRAP_PKG, null)
        if (!customPkg.isNullOrEmpty() && pkgName.equals(customPkg, ignoreCase = true)) {
            return true
        }
        return pkgName.contains("speedtrap", ignoreCase = true) ||
                pkgName.contains("locallife", ignoreCase = true) ||
                pkgName.contains("radardroid", ignoreCase = true) ||
                pkgName.contains("naviking", ignoreCase = true) ||
                pkgName.contains("polnav", ignoreCase = true) ||
                pkgName == SPEEDTRAP_PACKAGE
    }

    private fun processSpeedTrapNotification(sbn: StatusBarNotification) {
        val pkgName = sbn.packageName ?: ""
        lastNotificationTimeMillis = System.currentTimeMillis()

        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        lastNotificationTime = timeFormat.format(Date())
        lastPackageName = pkgName

        // 提取所有通知文字 (CharSequence 防禦 null 與各類型 extra 欄位)
        val extras = sbn.notification.extras
        val contentBuilder = StringBuilder()

        if (extras != null) {
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: ""
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
            val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString() ?: ""
            val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString() ?: ""

            contentBuilder.append(title).append(" ")
                .append(text).append(" ")
                .append(subText).append(" ")
                .append(bigText).append(" ")
                .append(infoText).append(" ")
                .append(summaryText).append(" ")

            // 遍歷所有 extras 欄位防禦自訂 key 與數值型別
            for (key in extras.keySet()) {
                val value = extras.get(key)
                if (value != null) {
                    if (value is CharSequence && value.isNotEmpty()) {
                        contentBuilder.append(value).append(" ")
                    } else if (value is Number) {
                        val keyLower = key.lowercase(Locale.ROOT)
                        if (keyLower.contains("limit")) {
                            contentBuilder.append(" 速限 ").append(value).append(" ")
                        } else if (keyLower.contains("speed") || keyLower.contains("velocity") || keyLower.contains("kph")) {
                            contentBuilder.append(" 目前時速 ").append(value).append(" ")
                        } else if (keyLower.contains("dist")) {
                            contentBuilder.append(" 距離 ").append(value).append("m ")
                        }
                    }
                }
            }
        }

        val ticker = sbn.notification.tickerText?.toString() ?: ""
        if (ticker.isNotEmpty()) {
            contentBuilder.append(ticker).append(" ")
        }

        val rawContent = contentBuilder.toString().trim()
        lastRawText = if (rawContent.isNotEmpty()) rawContent else "(通知內文為空)"

        val parsedData = parseNotificationContent(rawContent)

        // 雙軌時速融合：優先採用大於 0 之高頻 GPS 車速，若 GPS 計算中則採用神盾通知車速，確保永不卡死
        val effectiveSpeed = when {
            GpsSpeedManager.currentGpsSpeed > 0 -> GpsSpeedManager.currentGpsSpeed
            parsedData.currentSpeed > 0 -> parsedData.currentSpeed
            else -> 0
        }

        val finalData = parsedData.copy(currentSpeed = effectiveSpeed)
        latestData = finalData

        // 1. 推送更新給 CarWebGuru AppWidget
        CarHudWidgetProvider.updateWidgetData(
            context = this,
            speedLimit = finalData.speedLimit,
            distMeters = finalData.distanceMeters,
            currentSpeed = finalData.currentSpeed,
            camType = finalData.camType
        )

        // 2. 觸發即時回呼 (多觀察者派發)
        dispatchDataUpdated(finalData)
        onDebugInfoUpdated?.invoke()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn == null) return
        if (!isSpeedTrapPackage(sbn.packageName)) return

        lastNotificationTimeMillis = System.currentTimeMillis()

        // 檢查神盾是否還有其他作用中的通知
        val hasActiveSpeedTrap = try {
            activeNotifications?.any { isSpeedTrapPackage(it.packageName) } ?: false
        } catch (e: Exception) {
            false
        }

        if (!hasActiveSpeedTrap) {
            // 警報解除時：速限清空為 0 (HUD 顯示 --)，距離重設為 0，絕不鎖死 60
            val clearedData = SpeedTrapData(
                speedLimit = 0,
                distanceMeters = 0,
                currentSpeed = if (GpsSpeedManager.currentGpsSpeed > 0) GpsSpeedManager.currentGpsSpeed else latestData.currentSpeed,
                camType = "🟢 路況順暢"
            )
            latestData = clearedData

            CarHudWidgetProvider.updateWidgetData(
                context = this,
                speedLimit = 0,
                distMeters = 0,
                currentSpeed = clearedData.currentSpeed,
                camType = "🟢 路況順暢"
            )
            dispatchDataUpdated(clearedData)
            onDebugInfoUpdated?.invoke()
        }
    }

    private fun parseNotificationContent(content: String): SpeedTrapData {
        var limit = 0
        var dist = 0
        var speed = 0
        var camType = "測速照相"

        try {
            // 1. 匹配相機類型
            when {
                content.contains("科技執法") -> camType = "科技執法"
                content.contains("區間") -> camType = "區間測速"
                content.contains("流動") -> camType = "流動測速"
                content.contains("闖紅燈") -> camType = "闖紅燈照相"
                content.contains("固定") -> camType = "固定測速"
                content.contains("違規取締") -> camType = "違規取締"
                content.contains("未禮讓") -> camType = "未禮讓行人"
                content.contains("車距") -> camType = "未保持車距"
                content.contains("高架") -> camType = "高架測速"
                content.contains("測速") || content.contains("照相") -> camType = "測速照相"
            }

            // 2. 匹配距離 (優先解析距離，避免距離數值干擾速限判定)
            // 2a. 帶小數點之公里距離 (如: 1.2公里、0.8km，小數點必為距離)
            val decimalKmMatcher = PATTERN_DECIMAL_KM.matcher(content)
            if (decimalKmMatcher.find()) {
                val km = decimalKmMatcher.group(1)?.toFloatOrNull() ?: 0f
                dist = (km * 1000).toInt()
            }

            // 2b. 明確帶有「前方/距離/距/剩餘」的前綴公里數 (如: 前方 2 公里、距離 1 公里)
            if (dist == 0) {
                val prefixKmMatcher = PATTERN_PREFIX_KM.matcher(content)
                if (prefixKmMatcher.find()) {
                    val km = prefixKmMatcher.group(1)?.toFloatOrNull() ?: 0f
                    dist = (km * 1000).toInt()
                }
            }

            // 2c. 公尺/米/m 距離 (如: 500公尺、350m、400 米、前方 200m)
            if (dist == 0) {
                val mMatcher = PATTERN_METERS.matcher(content)
                if (mMatcher.find()) {
                    dist = mMatcher.group(1)?.toIntOrNull() ?: 0
                }
            }
            if (dist == 0) {
                // 排除 km/h、kph 之後的獨立 m 距離 (例如 350m, 400 m)
                val mStandaloneMatcher = PATTERN_METERS_STANDALONE.matcher(content)
                if (mStandaloneMatcher.find()) {
                    dist = mStandaloneMatcher.group(1)?.toIntOrNull() ?: 0
                }
            }

            // 3. 匹配目前車速 (若通知中有提及時速)
            // 支援: "目前時速: 55", "時速 60", "目前車速 70", "車速 80", "目前: 70"
            val speedMatcher = PATTERN_SPEED.matcher(content)
            if (speedMatcher.find()) {
                val s = speedMatcher.group(1)?.toIntOrNull() ?: 0
                if (s in 0..250) {
                    speed = s
                }
            }
            if (speed == 0) {
                val unitSpeedMatcher = PATTERN_SPEED_UNIT.matcher(content)
                while (unitSpeedMatcher.find()) {
                    val s = unitSpeedMatcher.group(1)?.toIntOrNull() ?: 0
                    if (s in 1..250 && s != dist) {
                        speed = s
                        break
                    }
                }
            }

            // 4. 匹配速限 (核心算法，完整解析各測速軟體實際格式)
            // 規則 A: 明確速限前綴 (支援: "限速 50", "速限: 60", "速限：70", "限制時速 110", "最高速限 100", "道路速限 60", "速限值 80", "限速50公里", "速限60km/h")
            val explicitLimitMatcher = PATTERN_EXPLICIT_LIMIT.matcher(content)
            if (explicitLimitMatcher.find()) {
                val l = explicitLimitMatcher.group(1)?.toIntOrNull() ?: 0
                if (l in 20..140) {
                    limit = l
                }
            }

            // 規則 B: 相機關鍵字後方緊接速限 (如: "固定測速照相 50公里", "固定測速 50", "固定照相 (50)", "區間測速 [60]", "科技執法 50公里", "流動照相 40")
            if (limit == 0) {
                val camFollowedByLimitMatcher = PATTERN_CAM_FOLLOWED_LIMIT.matcher(content)
                if (camFollowedByLimitMatcher.find()) {
                    val l = camFollowedByLimitMatcher.group(1)?.toIntOrNull() ?: 0
                    if (l in 20..140) {
                        limit = l
                    }
                }
            }

            // 規則 C: 括弧/方括號包圍之速限 (如: "[50] 固定測速照相", "(60) 區間測速", "固定測速 (50)")
            if (limit == 0) {
                val bracketMatcher = PATTERN_BRACKET_LIMIT.matcher(content)
                if (bracketMatcher.find()) {
                    val l = bracketMatcher.group(1)?.toIntOrNull() ?: 0
                    if (l in 20..140) {
                        limit = l
                    }
                }
            }

            // 規則 D: "XX公里" 或 "XX km/h" 且排除距離與目前時速後的速限值 (如: "前方 300 公尺 50公里 取締")
            if (limit == 0) {
                val kmUnitMatcher = PATTERN_KM_UNIT.matcher(content)
                while (kmUnitMatcher.find()) {
                    val l = kmUnitMatcher.group(1)?.toIntOrNull() ?: 0
                    if (l in 20..140 && l != dist && l != speed) {
                        limit = l
                        break
                    }
                }
            }

            // 5. 判斷是否為無警報之常駐/待命通知 (若無相機且無距離)
            val isStandbyNotification = (dist == 0 && limit == 0) && (
                content.contains("背景執行") ||
                content.contains("背景常駐") ||
                content.contains("定位完成") ||
                content.contains("GPS 定位中") ||
                content.contains("常駐通知") ||
                content.contains("路況順暢") ||
                content.contains("點擊返回神盾") ||
                content.contains("神盾正在背景")
            )

            if (isStandbyNotification) {
                camType = "🟢 神盾監控中"
                limit = 0
            } else if (dist == 0 && limit == 0 && (content.contains("神盾") || content.contains("常駐") || content.contains("背景"))) {
                camType = "🟢 神盾監控中"
                limit = 0
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 動態速限解析邏輯：
        // 1. 若本次通知成功解析出速限 (limit > 0)，立即採用該速限數值。
        // 2. 若相機警報倒數中 (dist > 0) 且既有快取已有速限，在倒數過程中延續該相機速限。
        // 3. 待命、無相機、或警報解除時速限為 0 (HUD 顯示 --)，絕不鎖定為 60！
        val effectiveLimit = when {
            limit > 0 -> limit
            dist > 0 && latestData.distanceMeters > 0 && latestData.speedLimit > 0 -> latestData.speedLimit
            else -> 0
        }

        // 方案三：區間測速均速與安全通過建議時速 (Safe Pass Target Speed) 逆算
        val isInterval = camType.contains("區間") || content.contains("區間")
        var intervalAvg = 0
        var safePass = 0

        if (isInterval) {
            val avgMatcher = PATTERN_INTERVAL_AVG.matcher(content)
            if (avgMatcher.find()) {
                intervalAvg = avgMatcher.group(1)?.toIntOrNull() ?: 0
            }

            if (effectiveLimit > 0) {
                // 台灣法規寬限門檻通常為速限 + 10 km/h，取保守安全閾值 (速限 + 5 km/h)
                val targetTolerance = effectiveLimit + 5
                if (intervalAvg > targetTolerance) {
                    // 目前均速超標：逆算需降至多少時速巡航，才能在通過終點時壓回法定安全範圍
                    val overDebt = intervalAvg - targetTolerance
                    safePass = (effectiveLimit - overDebt).coerceIn(30, effectiveLimit)
                } else {
                    safePass = effectiveLimit
                }
            }
        }

        return SpeedTrapData(
            speedLimit = effectiveLimit,
            distanceMeters = dist,
            currentSpeed = speed,
            camType = camType,
            rawText = content,
            isIntervalSpeedTrap = isInterval,
            intervalAverageSpeed = intervalAvg,
            intervalSafePassSpeed = safePass,
            isSpeedTrapAlive = true
        )
    }
}
