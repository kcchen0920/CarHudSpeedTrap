package com.carhud.speedtrap

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CarLauncherActivity : AppCompatActivity() {

    companion object {
        private const val PREF_NAME = "carhud_prefs"
        private const val KEY_DAY_MODE = "launcher_day_mode"
        private const val KEY_SPEEDTRAP_HORIZONTAL = "launcher_speedtrap_horizontal"
    }

    private val handler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("M月d日 EEEE", Locale.TRADITIONAL_CHINESE)

    private var isDayMode = false
    private var isSpeedTrapEnabled = true
    private var isSpeedTrapHorizontal = true
    private var cachedApps: List<LaunchableApp> = emptyList()
    private var drawerAdapter: AppDrawerAdapter? = null

    private lateinit var rootLauncher: FrameLayout
    private lateinit var driverRail: LinearLayout
    private lateinit var dividerRail: View
    private lateinit var dividerMedia: View
    private lateinit var dividerColumn: View
    private lateinit var dividerDrawer: View
    private lateinit var dividerSettings: View

    private lateinit var railHomeIndicator: View
    private lateinit var ivRailHome: ImageView
    private lateinit var railAa: ImageButton
    private lateinit var railMap: ImageButton
    private lateinit var railMusic: ImageButton
    private lateinit var railTheme: ImageButton
    private lateinit var railDrawer: ImageButton
    private lateinit var railSettings: ImageButton

    private lateinit var ivStatusWifi: ImageView
    private lateinit var tvStatusWifi: TextView
    private lateinit var tvClockTime: TextView
    private lateinit var tvClockDate: TextView

    private lateinit var cardSpeedTrap: LinearLayout
    private lateinit var paneSpeedometer: LinearLayout
    private lateinit var paneSpeedTrapControls: LinearLayout
    private lateinit var spacerSpeedTrapControls: View
    private lateinit var rowSpeedTrapButtons: LinearLayout
    private lateinit var btnSwitchSpeedTrapLayout: ImageButton
    private lateinit var dividerSpeedTrapInner: View
    private lateinit var ivSpeedTrapIcon: ImageView
    private lateinit var tvSpeedTrapTitle: TextView
    private lateinit var tvSpeedTrapBadge: TextView
    private lateinit var tvSpeedTrapSpeed: TextView
    private lateinit var tvSpeedTrapUnit: TextView
    private lateinit var btnToggleSpeedTrap: Button
    private lateinit var btnOpenSpeedTrapApp: Button
    private lateinit var tvSpeedTrapStatus: TextView

    private lateinit var tvMediaLabel: TextView
    private lateinit var tvMediaSub: TextView
    private lateinit var btnMediaPrev: ImageButton
    private lateinit var btnMediaPlay: ImageButton
    private lateinit var btnMediaNext: ImageButton

    private lateinit var tileAa: LinearLayout
    private lateinit var tileMap: LinearLayout
    private lateinit var tileWifi: LinearLayout
    private lateinit var tileYoutube: LinearLayout
    private lateinit var tileMusic: LinearLayout
    private lateinit var tileFacebook: LinearLayout

    private lateinit var boxIconAa: FrameLayout
    private lateinit var boxIconMap: FrameLayout
    private lateinit var boxIconWifi: FrameLayout
    private lateinit var boxIconYoutube: FrameLayout
    private lateinit var boxIconMusic: FrameLayout
    private lateinit var boxIconFacebook: FrameLayout

    private lateinit var ivTileAa: ImageView
    private lateinit var ivTileMap: ImageView
    private lateinit var ivTileWifi: ImageView
    private lateinit var ivTileYoutube: ImageView
    private lateinit var ivTileMusic: ImageView
    private lateinit var ivTileFacebook: ImageView

    private lateinit var wifiToggleTrack: FrameLayout
    private lateinit var wifiToggleThumb: View

    private lateinit var tvTitleAa: TextView
    private lateinit var tvTitleMap: TextView
    private lateinit var tvTitleWifi: TextView
    private lateinit var tvTitleYoutube: TextView
    private lateinit var tvTitleMusic: TextView
    private lateinit var tvTitleFacebook: TextView

    private lateinit var tvSubAa: TextView
    private lateinit var tvSubMap: TextView
    private lateinit var tvSubWifi: TextView
    private lateinit var tvSubYoutube: TextView
    private lateinit var tvSubMusic: TextView
    private lateinit var tvSubFacebook: TextView

    private lateinit var overlayDrawer: LinearLayout
    private lateinit var overlaySettings: LinearLayout
    private lateinit var gridAllApps: GridView
    private lateinit var tvDrawerTitle: TextView
    private lateinit var tvDrawerHint: TextView
    private lateinit var btnCloseDrawer: Button
    private lateinit var tvSettingsTitle: TextView
    private lateinit var btnCloseSettings: Button
    private lateinit var tvSetThemeLabel: TextView
    private lateinit var tvSetThemeSub: TextView
    private lateinit var btnSetToggleTheme: Button
    private lateinit var tvSetLayoutLabel: TextView
    private lateinit var tvSetLayoutSub: TextView
    private lateinit var btnSetToggleLayout: Button
    private lateinit var tvSetBindingHeader: TextView
    private lateinit var btnBindAa: Button
    private lateinit var btnBindMap: Button
    private lateinit var btnBindYoutube: Button
    private lateinit var btnBindMusic: Button
    private lateinit var btnBindFacebook: Button
    private lateinit var btnSetDefaultHome: Button
    private lateinit var btnOpenConsole: Button

    private val clockTicker = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 1000L)
        }
    }

    private val wifiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateWifiUi()
        }
    }

    private val speedTrapDataListener: (SpeedTrapData) -> Unit = { data ->
        runOnUiThread { updateSpeedTrapUi(data, GpsSpeedManager.currentGpsSpeed) }
    }

    private val gpsSpeedListener: (Int, String) -> Unit = { speed, _ ->
        runOnUiThread { updateSpeedTrapUi(SpeedTrapListenerService.latestData, speed) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_car_launcher)
        enableImmersiveMode()
        bindViews()

        val prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        isDayMode = prefs.getBoolean(KEY_DAY_MODE, false)
        isSpeedTrapEnabled = prefs.getBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, true)
        isSpeedTrapHorizontal = prefs.getBoolean(KEY_SPEEDTRAP_HORIZONTAL, true)

        setupListeners()
        applyTheme()
        applySpeedTrapLayoutMode()
        refreshTileSubtitles()
        updateClock()
        updateWifiUi()
        updateSpeedTrapUi(SpeedTrapListenerService.latestData, GpsSpeedManager.currentGpsSpeed)

        // Preload installed apps off UI thread for smooth drawer opening
        preloadInstalledApps()

        // Ensure SpeedTrap engine matches saved toggle state on launch
        if (isSpeedTrapEnabled) {
            GpsSpeedManager.startListening(this)
            TopHudOverlayService.startIfEnabled(this)
        }
    }

    private fun bindViews() {
        rootLauncher = findViewById(R.id.root_launcher)
        driverRail = findViewById(R.id.driver_rail)
        dividerRail = findViewById(R.id.divider_rail)
        dividerMedia = findViewById(R.id.divider_media)
        dividerColumn = findViewById(R.id.divider_column)
        dividerDrawer = findViewById(R.id.divider_drawer)
        dividerSettings = findViewById(R.id.divider_settings)

        railHomeIndicator = findViewById(R.id.rail_home_indicator)
        ivRailHome = findViewById(R.id.iv_rail_home)
        railAa = findViewById(R.id.rail_aa)
        railMap = findViewById(R.id.rail_map)
        railMusic = findViewById(R.id.rail_music)
        railTheme = findViewById(R.id.rail_theme)
        railDrawer = findViewById(R.id.rail_drawer)
        railSettings = findViewById(R.id.rail_settings)

        ivStatusWifi = findViewById(R.id.iv_status_wifi)
        tvStatusWifi = findViewById(R.id.tv_status_wifi)
        tvClockTime = findViewById(R.id.tv_clock_time)
        tvClockDate = findViewById(R.id.tv_clock_date)

        cardSpeedTrap = findViewById(R.id.card_speedtrap)
        paneSpeedometer = findViewById(R.id.pane_speedometer)
        paneSpeedTrapControls = findViewById(R.id.pane_speedtrap_controls)
        spacerSpeedTrapControls = findViewById(R.id.spacer_speedtrap_controls)
        rowSpeedTrapButtons = findViewById(R.id.row_speedtrap_buttons)
        btnSwitchSpeedTrapLayout = findViewById(R.id.btn_switch_speedtrap_layout)
        dividerSpeedTrapInner = findViewById(R.id.divider_speedtrap_inner)
        ivSpeedTrapIcon = findViewById(R.id.iv_speedtrap_icon)
        tvSpeedTrapTitle = findViewById(R.id.tv_speedtrap_title)
        tvSpeedTrapBadge = findViewById(R.id.tv_speedtrap_badge)
        tvSpeedTrapSpeed = findViewById(R.id.tv_speedtrap_speed)
        tvSpeedTrapUnit = findViewById(R.id.tv_speedtrap_unit)
        btnToggleSpeedTrap = findViewById(R.id.btn_toggle_speedtrap)
        btnOpenSpeedTrapApp = findViewById(R.id.btn_open_speedtrap_app)
        tvSpeedTrapStatus = findViewById(R.id.tv_speedtrap_status)

        tvMediaLabel = findViewById(R.id.tv_media_label)
        tvMediaSub = findViewById(R.id.tv_media_sub)
        btnMediaPrev = findViewById(R.id.btn_media_prev)
        btnMediaPlay = findViewById(R.id.btn_media_play)
        btnMediaNext = findViewById(R.id.btn_media_next)

        tileAa = findViewById(R.id.tile_aa)
        tileMap = findViewById(R.id.tile_map)
        tileWifi = findViewById(R.id.tile_wifi)
        tileYoutube = findViewById(R.id.tile_youtube)
        tileMusic = findViewById(R.id.tile_music)
        tileFacebook = findViewById(R.id.tile_facebook)

        boxIconAa = findViewById(R.id.box_icon_aa)
        boxIconMap = findViewById(R.id.box_icon_map)
        boxIconWifi = findViewById(R.id.box_icon_wifi)
        boxIconYoutube = findViewById(R.id.box_icon_youtube)
        boxIconMusic = findViewById(R.id.box_icon_music)
        boxIconFacebook = findViewById(R.id.box_icon_facebook)

        ivTileAa = findViewById(R.id.iv_tile_aa)
        ivTileMap = findViewById(R.id.iv_tile_map)
        ivTileWifi = findViewById(R.id.iv_tile_wifi)
        ivTileYoutube = findViewById(R.id.iv_tile_youtube)
        ivTileMusic = findViewById(R.id.iv_tile_music)
        ivTileFacebook = findViewById(R.id.iv_tile_facebook)

        wifiToggleTrack = findViewById(R.id.wifi_toggle_track)
        wifiToggleThumb = findViewById(R.id.wifi_toggle_thumb)

        tvTitleAa = findViewById(R.id.tv_title_aa)
        tvTitleMap = findViewById(R.id.tv_title_map)
        tvTitleWifi = findViewById(R.id.tv_title_wifi)
        tvTitleYoutube = findViewById(R.id.tv_title_youtube)
        tvTitleMusic = findViewById(R.id.tv_title_music)
        tvTitleFacebook = findViewById(R.id.tv_title_facebook)

        tvSubAa = findViewById(R.id.tv_sub_aa)
        tvSubMap = findViewById(R.id.tv_sub_map)
        tvSubWifi = findViewById(R.id.tv_sub_wifi)
        tvSubYoutube = findViewById(R.id.tv_sub_youtube)
        tvSubMusic = findViewById(R.id.tv_sub_music)
        tvSubFacebook = findViewById(R.id.tv_sub_facebook)

        overlayDrawer = findViewById(R.id.overlay_app_drawer)
        overlaySettings = findViewById(R.id.overlay_settings)
        gridAllApps = findViewById(R.id.grid_all_apps)
        tvDrawerTitle = findViewById(R.id.tv_drawer_title)
        tvDrawerHint = findViewById(R.id.tv_drawer_hint)
        btnCloseDrawer = findViewById(R.id.btn_close_drawer)
        tvSettingsTitle = findViewById(R.id.tv_settings_title)
        btnCloseSettings = findViewById(R.id.btn_close_settings)
        tvSetThemeLabel = findViewById(R.id.tv_set_theme_label)
        tvSetThemeSub = findViewById(R.id.tv_set_theme_sub)
        btnSetToggleTheme = findViewById(R.id.btn_set_toggle_theme)
        tvSetLayoutLabel = findViewById(R.id.tv_set_layout_label)
        tvSetLayoutSub = findViewById(R.id.tv_set_layout_sub)
        btnSetToggleLayout = findViewById(R.id.btn_set_toggle_layout)
        tvSetBindingHeader = findViewById(R.id.tv_set_binding_header)
        btnBindAa = findViewById(R.id.btn_bind_aa)
        btnBindMap = findViewById(R.id.btn_bind_map)
        btnBindYoutube = findViewById(R.id.btn_bind_youtube)
        btnBindMusic = findViewById(R.id.btn_bind_music)
        btnBindFacebook = findViewById(R.id.btn_bind_facebook)
        btnSetDefaultHome = findViewById(R.id.btn_set_default_home)
        btnOpenConsole = findViewById(R.id.btn_open_console)
    }

    private fun setupListeners() {
        findViewById<View>(R.id.rail_home).setOnClickListener { closeOverlays() }
        railAa.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_AA) }
        railMap.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_MAP) }
        railMusic.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_MUSIC) }

        railTheme.setOnClickListener { toggleDayNightMode() }
        railDrawer.setOnClickListener { toggleOverlay(overlayDrawer) }
        railSettings.setOnClickListener { toggleOverlay(overlaySettings) }

        // Independent Side-by-Side / Stacked SpeedTrap & GPS Speedometer Controls
        btnToggleSpeedTrap.setOnClickListener { toggleSpeedTrapModule() }
        btnOpenSpeedTrapApp.setOnClickListener { onSpeedTrapCardClicked() }
        paneSpeedometer.setOnClickListener { onSpeedTrapCardClicked() }
        btnSwitchSpeedTrapLayout.setOnClickListener { toggleSpeedTrapLayoutMode() }

        // Media strip controls
        btnMediaPrev.setOnClickListener { LauncherAppHelper.dispatchMediaKey(this, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
        btnMediaPlay.setOnClickListener { LauncherAppHelper.dispatchMediaKey(this, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        btnMediaNext.setOnClickListener { LauncherAppHelper.dispatchMediaKey(this, KeyEvent.KEYCODE_MEDIA_NEXT) }

        // 6 Core Tiles (Click = Launch/Toggle, Long-press = Rebind/Settings)
        tileAa.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_AA) }
        tileAa.setOnLongClickListener { showBindAppDialog(LauncherAppHelper.SLOT_AA, "Android Auto"); true }

        tileMap.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_MAP) }
        tileMap.setOnLongClickListener { showBindAppDialog(LauncherAppHelper.SLOT_MAP, "地圖導航"); true }

        tileWifi.setOnClickListener {
            QuickSwitchHelper.toggleWifi(this)
            handler.postDelayed({ updateWifiUi() }, 500L)
            handler.postDelayed({ updateWifiUi() }, 1800L)
        }
        tileWifi.setOnLongClickListener {
            try {
                startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                Toast.makeText(this, "無法開啟 Wi-Fi 設定", Toast.LENGTH_SHORT).show()
            }
            true
        }

        tileYoutube.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_YOUTUBE) }
        tileYoutube.setOnLongClickListener { showBindAppDialog(LauncherAppHelper.SLOT_YOUTUBE, "YouTube"); true }

        tileMusic.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_MUSIC) }
        tileMusic.setOnLongClickListener { showBindAppDialog(LauncherAppHelper.SLOT_MUSIC, "音樂"); true }

        tileFacebook.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_FACEBOOK) }
        tileFacebook.setOnLongClickListener { showBindAppDialog(LauncherAppHelper.SLOT_FACEBOOK, "Facebook"); true }

        // Overlay close buttons
        btnCloseDrawer.setOnClickListener { closeOverlays() }
        btnCloseSettings.setOnClickListener { closeOverlays() }

        // Settings overlay controls
        btnSetToggleTheme.setOnClickListener { toggleDayNightMode() }
        btnSetToggleLayout.setOnClickListener { toggleSpeedTrapLayoutMode() }
        btnBindAa.setOnClickListener { showBindAppDialog(LauncherAppHelper.SLOT_AA, "Android Auto") }
        btnBindMap.setOnClickListener { showBindAppDialog(LauncherAppHelper.SLOT_MAP, "地圖導航") }
        btnBindYoutube.setOnClickListener { showBindAppDialog(LauncherAppHelper.SLOT_YOUTUBE, "YouTube") }
        btnBindMusic.setOnClickListener { showBindAppDialog(LauncherAppHelper.SLOT_MUSIC, "音樂") }
        btnBindFacebook.setOnClickListener { showBindAppDialog(LauncherAppHelper.SLOT_FACEBOOK, "Facebook") }

        btnSetDefaultHome.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(this, "無法開啟系統桌面設定", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnOpenConsole.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }

        gridAllApps.setOnItemClickListener { _, _, position, _ ->
            val app = cachedApps.getOrNull(position) ?: return@setOnItemClickListener
            if (LauncherAppHelper.launchPackage(this, app.packageName)) {
                closeOverlays()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(wifiReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(wifiReceiver, filter)
        }
        SpeedTrapListenerService.addDataListener(speedTrapDataListener)
        GpsSpeedManager.addSpeedListener(gpsSpeedListener)
        handler.post(clockTicker)
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
        val prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        isSpeedTrapEnabled = prefs.getBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, true)
        refreshTileSubtitles()
        updateWifiUi()
        updateSpeedTrapUi(SpeedTrapListenerService.latestData, GpsSpeedManager.currentGpsSpeed)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(clockTicker)
        SpeedTrapListenerService.removeDataListener(speedTrapDataListener)
        GpsSpeedManager.removeSpeedListener(gpsSpeedListener)
        try {
            unregisterReceiver(wifiReceiver)
        } catch (_: Exception) {
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableImmersiveMode()
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (overlayDrawer.visibility == View.VISIBLE || overlaySettings.visibility == View.VISIBLE) {
            closeOverlays()
            return
        }
        // Home Launcher should not exit on Back press
    }

    private fun enableImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }

    private fun updateClock() {
        val now = Date()
        tvClockTime.text = timeFormat.format(now)
        tvClockDate.text = dateFormat.format(now)
    }

    private fun toggleDayNightMode() {
        isDayMode = !isDayMode
        getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DAY_MODE, isDayMode)
            .apply()
        applyTheme()
        updateWifiUi()
        updateSpeedTrapUi(SpeedTrapListenerService.latestData, GpsSpeedManager.currentGpsSpeed)
        drawerAdapter?.notifyDataSetChanged()
    }

    private fun applyTheme() {
        val bgScreen = if (isDayMode) 0xFFF1F3F6.toInt() else 0xFF111317.toInt()
        val bgRail = if (isDayMode) 0xFFE5E9F0.toInt() else 0xFF0C0E12.toInt()
        val bgOverlay = if (isDayMode) 0xF0F1F3F6.toInt() else 0xEB0E1014.toInt()
        val textPrimary = if (isDayMode) 0xFF111317.toInt() else 0xFFF2F5FA.toInt()
        val textSecondary = if (isDayMode) 0xFF5B6472.toInt() else 0xFF98A2B3.toInt()
        val textTertiary = if (isDayMode) 0xFF848E9C.toInt() else 0xFF667085.toInt()
        val accent = if (isDayMode) 0xFF2D3A4F.toInt() else 0xFFDCE4F2.toInt()
        val accentText = if (isDayMode) 0xFFFFFFFF.toInt() else 0xFF111317.toInt()
        val dividerColor = if (isDayMode) 0x1A111317 else 0x1ADCE4F2

        val tileBg = if (isDayMode) R.drawable.bg_tesla_tile_day else R.drawable.bg_tesla_tile_night
        val tileFeaturedBg = if (isDayMode) R.drawable.bg_tesla_tile_featured_day else R.drawable.bg_tesla_tile_featured_night
        val iconBoxBg = if (isDayMode) R.drawable.bg_tesla_icon_box_day else R.drawable.bg_tesla_icon_box_night
        val playBg = if (isDayMode) R.drawable.bg_tesla_circle_accent_day else R.drawable.bg_tesla_circle_accent_night

        rootLauncher.setBackgroundColor(bgScreen)
        driverRail.setBackgroundColor(bgRail)
        overlayDrawer.setBackgroundColor(bgOverlay)
        overlaySettings.setBackgroundColor(bgOverlay)

        dividerRail.setBackgroundColor(dividerColor)
        dividerMedia.setBackgroundColor(dividerColor)
        dividerColumn.setBackgroundColor(dividerColor)
        dividerSpeedTrapInner.setBackgroundColor(dividerColor)
        dividerDrawer.setBackgroundColor(dividerColor)
        dividerSettings.setBackgroundColor(dividerColor)

        val accentTint = ColorStateList.valueOf(accent)
        val secondaryTint = ColorStateList.valueOf(textSecondary)
        val primaryTint = ColorStateList.valueOf(textPrimary)

        railHomeIndicator.setBackgroundColor(accent)
        updateRailHighlights()
        railAa.imageTintList = secondaryTint
        railMap.imageTintList = secondaryTint
        railMusic.imageTintList = secondaryTint
        railTheme.imageTintList = secondaryTint

        tvClockTime.setTextColor(textPrimary)
        tvClockDate.setTextColor(textSecondary)
        tvSpeedTrapUnit.setTextColor(textSecondary)
        btnOpenSpeedTrapApp.setBackgroundResource(
            if (isDayMode) R.drawable.bg_tesla_btn_subtle_day else R.drawable.bg_tesla_btn_subtle_night
        )
        btnOpenSpeedTrapApp.setTextColor(textPrimary)
        tvSpeedTrapBadge.setBackgroundResource(
            if (isDayMode) R.drawable.bg_tesla_btn_subtle_day else R.drawable.bg_tesla_btn_subtle_night
        )
        tvMediaLabel.setTextColor(textPrimary)
        tvMediaSub.setTextColor(textSecondary)
        btnMediaPrev.imageTintList = primaryTint
        btnMediaNext.imageTintList = primaryTint
        btnMediaPlay.setBackgroundResource(playBg)
        btnMediaPlay.imageTintList = ColorStateList.valueOf(accentText)

        // Tiles
        tileAa.setBackgroundResource(tileFeaturedBg)
        tileMap.setBackgroundResource(tileBg)
        tileWifi.setBackgroundResource(tileBg)
        tileYoutube.setBackgroundResource(tileBg)
        tileMusic.setBackgroundResource(tileBg)
        tileFacebook.setBackgroundResource(tileBg)

        listOf(boxIconAa, boxIconMap, boxIconWifi, boxIconYoutube, boxIconMusic, boxIconFacebook)
            .forEach { it.setBackgroundResource(iconBoxBg) }
        listOf(ivTileAa, ivTileMap, ivTileWifi, ivTileYoutube, ivTileMusic, ivTileFacebook)
            .forEach { it.imageTintList = accentTint }
        listOf(tvTitleAa, tvTitleMap, tvTitleWifi, tvTitleYoutube, tvTitleMusic, tvTitleFacebook)
            .forEach { it.setTextColor(textPrimary) }
        listOf(tvSubAa, tvSubMap, tvSubWifi, tvSubYoutube, tvSubMusic, tvSubFacebook)
            .forEach { it.setTextColor(textSecondary) }

        // Overlays
        tvDrawerTitle.setTextColor(textPrimary)
        tvDrawerHint.setTextColor(textTertiary)
        btnCloseDrawer.setBackgroundResource(tileBg)
        btnCloseDrawer.setTextColor(textPrimary)

        tvSettingsTitle.setTextColor(textPrimary)
        btnCloseSettings.setBackgroundResource(tileBg)
        btnCloseSettings.setTextColor(textPrimary)
        tvSetThemeLabel.setTextColor(textPrimary)
        tvSetThemeSub.setTextColor(textSecondary)
        tvSetThemeSub.text = if (isDayMode) "目前：日間霧面淺色" else "目前：夜間深色石墨"
        btnSetToggleTheme.setBackgroundResource(tileBg)
        btnSetToggleTheme.setTextColor(textPrimary)
        tvSetLayoutLabel.setTextColor(textPrimary)
        tvSetLayoutSub.setTextColor(textSecondary)
        tvSetLayoutSub.text = if (isSpeedTrapHorizontal) "目前：水平並列顯示" else "目前：上下獨立顯示（不並列）"
        btnSetToggleLayout.setBackgroundResource(tileBg)
        btnSetToggleLayout.setTextColor(textPrimary)
        btnSwitchSpeedTrapLayout.imageTintList = secondaryTint
        tvSetBindingHeader.setTextColor(textSecondary)

        listOf(btnBindAa, btnBindMap, btnBindYoutube, btnBindMusic, btnBindFacebook, btnOpenConsole).forEach { btn ->
            btn.setBackgroundResource(tileBg)
            btn.setTextColor(textPrimary)
        }
        btnSetDefaultHome.setBackgroundResource(tileFeaturedBg)
        btnSetDefaultHome.setTextColor(textPrimary)

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun toggleSpeedTrapLayoutMode() {
        isSpeedTrapHorizontal = !isSpeedTrapHorizontal
        getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SPEEDTRAP_HORIZONTAL, isSpeedTrapHorizontal)
            .apply()
        applySpeedTrapLayoutMode()
        Toast.makeText(
            this,
            if (isSpeedTrapHorizontal) "已切換為水平並列顯示" else "已切換為上下獨立顯示",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun applySpeedTrapLayoutMode() {
        if (isSpeedTrapHorizontal) {
            cardSpeedTrap.orientation = LinearLayout.HORIZONTAL
            cardSpeedTrap.weightSum = 100f

            paneSpeedometer.layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                52f
            )

            dividerSpeedTrapInner.layoutParams = LinearLayout.LayoutParams(
                dp(1),
                ViewGroup.LayoutParams.MATCH_PARENT
            ).apply {
                marginStart = dp(14)
                marginEnd = dp(14)
                topMargin = 0
                bottomMargin = 0
            }

            paneSpeedTrapControls.layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                48f
            )

            spacerSpeedTrapControls.visibility = View.VISIBLE

            rowSpeedTrapButtons.orientation = LinearLayout.VERTICAL
            rowSpeedTrapButtons.weightSum = 0f

            btnToggleSpeedTrap.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            )
            btnOpenSpeedTrapApp.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply {
                topMargin = dp(8)
            }

            tvSetLayoutSub.text = "目前：水平並列顯示"
        } else {
            cardSpeedTrap.orientation = LinearLayout.VERTICAL
            cardSpeedTrap.weightSum = 0f

            paneSpeedometer.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )

            dividerSpeedTrapInner.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply {
                marginStart = 0
                marginEnd = 0
                topMargin = dp(10)
                bottomMargin = dp(10)
            }

            paneSpeedTrapControls.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                0f
            )

            spacerSpeedTrapControls.visibility = View.GONE

            rowSpeedTrapButtons.orientation = LinearLayout.HORIZONTAL
            rowSpeedTrapButtons.weightSum = 100f

            btnToggleSpeedTrap.layoutParams = LinearLayout.LayoutParams(
                0,
                dp(48),
                58f
            ).apply {
                marginEnd = dp(8)
            }
            btnOpenSpeedTrapApp.layoutParams = LinearLayout.LayoutParams(
                0,
                dp(48),
                42f
            )

            tvSetLayoutSub.text = "目前：上下獨立顯示（不並列）"
        }
    }

    private fun refreshTileSubtitles() {
        tvSubMap.text = LauncherAppHelper.getBoundAppLabel(this, LauncherAppHelper.SLOT_MAP)
        tvSubYoutube.text = LauncherAppHelper.getBoundAppLabel(this, LauncherAppHelper.SLOT_YOUTUBE)
        val musicLabel = LauncherAppHelper.getBoundAppLabel(this, LauncherAppHelper.SLOT_MUSIC)
        tvSubMusic.text = musicLabel
        tvMediaSub.text = musicLabel
        tvSubFacebook.text = LauncherAppHelper.getBoundAppLabel(this, LauncherAppHelper.SLOT_FACEBOOK)
        tvSubAa.text = "無線投屏 · 就緒"
    }

    private fun updateWifiUi() {
        val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val isEnabled = try {
            @Suppress("DEPRECATION")
            wifiManager?.isWifiEnabled == true
        } catch (_: Exception) {
            false
        }

        val ssid = if (isEnabled) getConnectedSsid(wifiManager) else null
        val textPrimary = if (isDayMode) 0xFF111317.toInt() else 0xFFF2F5FA.toInt()
        val textSecondary = if (isDayMode) 0xFF5B6472.toInt() else 0xFF98A2B3.toInt()
        val textTertiary = if (isDayMode) 0xFF848E9C.toInt() else 0xFF667085.toInt()
        val accent = if (isDayMode) 0xFF2D3A4F.toInt() else 0xFFDCE4F2.toInt()

        val thumbParams = wifiToggleThumb.layoutParams as FrameLayout.LayoutParams
        if (isEnabled) {
            wifiToggleTrack.setBackgroundResource(if (isDayMode) R.drawable.bg_tesla_pill_on_day else R.drawable.bg_tesla_pill_on)
            wifiToggleThumb.setBackgroundResource(if (isDayMode) R.drawable.bg_tesla_thumb_light else R.drawable.bg_tesla_thumb_dark)
            thumbParams.gravity = Gravity.END or Gravity.CENTER_VERTICAL
            wifiToggleThumb.layoutParams = thumbParams

            ivTileWifi.alpha = 1f
            ivStatusWifi.imageTintList = ColorStateList.valueOf(accent)
            tvStatusWifi.setTextColor(textPrimary)
            tvSubWifi.setTextColor(textSecondary)

            if (!ssid.isNullOrEmpty()) {
                tvStatusWifi.text = ssid
                tvSubWifi.text = "已連線 · $ssid"
            } else {
                tvStatusWifi.text = "Wi-Fi 已開啟"
                tvSubWifi.text = "已開啟 · 等待連線"
            }
        } else {
            wifiToggleTrack.setBackgroundResource(if (isDayMode) R.drawable.bg_tesla_pill_off_day else R.drawable.bg_tesla_pill_off)
            wifiToggleThumb.setBackgroundResource(R.drawable.bg_tesla_thumb_muted)
            thumbParams.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            wifiToggleThumb.layoutParams = thumbParams

            ivTileWifi.alpha = 0.42f
            ivStatusWifi.imageTintList = ColorStateList.valueOf(textTertiary)
            tvStatusWifi.setTextColor(textTertiary)
            tvStatusWifi.text = "Wi-Fi 已關閉"
            tvSubWifi.setTextColor(textTertiary)
            tvSubWifi.text = "已關閉"
        }
    }

    private fun getConnectedSsid(wifiManager: WifiManager?): String? {
        return try {
            @Suppress("DEPRECATION")
            val info: WifiInfo? = wifiManager?.connectionInfo
            val raw = info?.ssid ?: return null
            if (raw.isEmpty() || raw == "<unknown ssid>" || raw == "0x") null
            else raw.replace("\"", "")
        } catch (_: Exception) {
            null
        }
    }

    private fun toggleSpeedTrapModule() {
        isSpeedTrapEnabled = !isSpeedTrapEnabled
        getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, isSpeedTrapEnabled)
            .putBoolean(BootReceiver.KEY_AUTO_START_HUD, isSpeedTrapEnabled)
            .apply()

        if (isSpeedTrapEnabled) {
            GpsSpeedManager.startListening(this)
            SpeedTrapListenerService.forceRebind(this)
            TopHudOverlayService.startIfEnabled(this)
            SpeedTrapAutoLauncher.startSpeedTrapIfNeeded(this, bringHomeToFront = false)
            Toast.makeText(this, "已開啟神盾測速監控與 HUD", Toast.LENGTH_SHORT).show()
        } else {
            stopService(Intent(this, TopHudOverlayService::class.java))
            GpsSpeedManager.stopListening()
            Toast.makeText(this, "已關閉神盾測速監控與 HUD", Toast.LENGTH_SHORT).show()
        }

        updateSpeedTrapUi(SpeedTrapListenerService.latestData, GpsSpeedManager.currentGpsSpeed)
    }

    private fun onSpeedTrapCardClicked() {
        if (!isSpeedTrapEnabled) {
            Toast.makeText(this, "神盾測速目前已關閉，點擊右側開關可立即啟用", Toast.LENGTH_SHORT).show()
            return
        }
        val hasNotif = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        if (!hasNotif) {
            Toast.makeText(this, "請先啟用通知存取權以讀取神盾測速訊號", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, MainActivity::class.java))
            return
        }
        SpeedTrapAutoLauncher.startSpeedTrapIfNeeded(this, bringHomeToFront = false, forceLaunch = true)
    }

    private fun updateSpeedTrapUi(data: SpeedTrapData, gpsSpeed: Int) {
        val textPrimary = if (isDayMode) 0xFF111317.toInt() else 0xFFF2F5FA.toInt()
        val textSecondary = if (isDayMode) 0xFF5B6472.toInt() else 0xFF98A2B3.toInt()
        val textTertiary = if (isDayMode) 0xFF848E9C.toInt() else 0xFF667085.toInt()
        val accent = if (isDayMode) 0xFF2D3A4F.toInt() else 0xFFDCE4F2.toInt()
        val accentText = if (isDayMode) 0xFFFFFFFF.toInt() else 0xFF111317.toInt()
        val alertFg = if (isDayMode) 0xFFD97706.toInt() else 0xFFF59E0B.toInt()
        val alertText = if (isDayMode) 0xFF92400E.toInt() else 0xFFFDE68A.toInt()

        val subtleBg = if (isDayMode) R.drawable.bg_tesla_btn_subtle_day else R.drawable.bg_tesla_btn_subtle_night

        if (!isSpeedTrapEnabled) {
            cardSpeedTrap.setBackgroundResource(if (isDayMode) R.drawable.bg_tesla_tile_day else R.drawable.bg_tesla_tile_night)
            cardSpeedTrap.alpha = 0.78f

            ivSpeedTrapIcon.imageTintList = ColorStateList.valueOf(textTertiary)
            tvSpeedTrapTitle.setTextColor(textPrimary)
            tvSpeedTrapBadge.setBackgroundResource(subtleBg)
            tvSpeedTrapBadge.setTextColor(textTertiary)
            tvSpeedTrapBadge.text = "已關閉"

            tvSpeedTrapSpeed.setTextColor(textTertiary)
            tvSpeedTrapSpeed.text = "--"
            tvSpeedTrapUnit.setTextColor(textTertiary)
            tvSpeedTrapUnit.text = "km/h"
            tvSpeedTrapStatus.setTextColor(textTertiary)
            tvSpeedTrapStatus.text = "神盾測速已關閉"

            btnToggleSpeedTrap.setBackgroundResource(
                if (isDayMode) R.drawable.bg_tesla_btn_off_day else R.drawable.bg_tesla_btn_off_night
            )
            btnToggleSpeedTrap.setTextColor(textPrimary)
            btnToggleSpeedTrap.text = "啟動神盾"

            btnOpenSpeedTrapApp.setBackgroundResource(subtleBg)
            btnOpenSpeedTrapApp.setTextColor(textSecondary)
            btnOpenSpeedTrapApp.alpha = 0.6f
            btnOpenSpeedTrapApp.text = "開啟神盾 App"
            return
        }

        val effectiveSpeed = if (gpsSpeed > 0) gpsSpeed else data.currentSpeed
        val hasAlert = data.distanceMeters > 0 || data.speedLimit > 0
        val hasNotif = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

        cardSpeedTrap.alpha = 1f
        tvSpeedTrapTitle.setTextColor(textPrimary)
        tvSpeedTrapUnit.text = "km/h"
        btnOpenSpeedTrapApp.setBackgroundResource(subtleBg)
        btnOpenSpeedTrapApp.setTextColor(textPrimary)
        btnOpenSpeedTrapApp.alpha = 1f
        btnOpenSpeedTrapApp.text = if (hasNotif) "開啟神盾 App" else "前往開啟權限"

        if (hasAlert) {
            cardSpeedTrap.setBackgroundResource(
                if (isDayMode) R.drawable.bg_tesla_speedtrap_alert_day else R.drawable.bg_tesla_speedtrap_alert
            )
            ivSpeedTrapIcon.imageTintList = ColorStateList.valueOf(alertFg)
            tvSpeedTrapBadge.setBackgroundResource(subtleBg)
            tvSpeedTrapBadge.setTextColor(alertFg)
            tvSpeedTrapBadge.text = "測速警報"

            tvSpeedTrapSpeed.setTextColor(alertText)
            tvSpeedTrapSpeed.text = "$effectiveSpeed"
            tvSpeedTrapUnit.setTextColor(alertFg)

            val parts = ArrayList<String>()
            if (data.camType.isNotBlank()) parts.add(data.camType)
            if (data.distanceMeters > 0) parts.add("${data.distanceMeters}m")
            if (data.speedLimit > 0) parts.add("限速 ${data.speedLimit}")
            tvSpeedTrapStatus.setTextColor(alertText)
            tvSpeedTrapStatus.text = parts.joinToString(" · ")

            btnToggleSpeedTrap.setBackgroundResource(R.drawable.bg_tesla_btn_alert)
            btnToggleSpeedTrap.setTextColor(0xFF111317.toInt())
            btnToggleSpeedTrap.text = "警報中 · 關閉"
        } else {
            cardSpeedTrap.setBackgroundResource(if (isDayMode) R.drawable.bg_tesla_tile_day else R.drawable.bg_tesla_tile_night)
            ivSpeedTrapIcon.imageTintList = ColorStateList.valueOf(accent)
            tvSpeedTrapBadge.setBackgroundResource(subtleBg)
            tvSpeedTrapBadge.setTextColor(accent)
            tvSpeedTrapBadge.text = if (hasNotif) "監控中" else "待授權"

            tvSpeedTrapSpeed.setTextColor(textPrimary)
            tvSpeedTrapSpeed.text = if (GpsSpeedManager.isGpsActive || effectiveSpeed > 0) "$effectiveSpeed" else "0"
            tvSpeedTrapUnit.setTextColor(textSecondary)

            tvSpeedTrapStatus.setTextColor(textSecondary)
            tvSpeedTrapStatus.text = if (hasNotif) {
                "GPS 巡航中 · 前方無測速"
            } else {
                "請開啟通知存取權以讀取測速"
            }

            btnToggleSpeedTrap.setBackgroundResource(
                if (isDayMode) R.drawable.bg_tesla_btn_primary_day else R.drawable.bg_tesla_btn_primary_night
            )
            btnToggleSpeedTrap.setTextColor(accentText)
            btnToggleSpeedTrap.text = "已啟動 · 關閉"
        }
    }

    private fun toggleOverlay(target: View) {
        val shouldOpen = target.visibility != View.VISIBLE
        closeOverlays()
        if (shouldOpen) {
            target.visibility = View.VISIBLE
            if (target === overlayDrawer && cachedApps.isEmpty()) {
                preloadInstalledApps()
            }
        }
        updateRailHighlights()
    }

    private fun closeOverlays() {
        overlayDrawer.visibility = View.GONE
        overlaySettings.visibility = View.GONE
        updateRailHighlights()
    }

    private fun updateRailHighlights() {
        val accent = if (isDayMode) 0xFF2D3A4F.toInt() else 0xFFDCE4F2.toInt()
        val secondary = if (isDayMode) 0xFF5B6472.toInt() else 0xFF98A2B3.toInt()
        val drawerOpen = overlayDrawer.visibility == View.VISIBLE
        val settingsOpen = overlaySettings.visibility == View.VISIBLE
        val homeActive = !drawerOpen && !settingsOpen

        railHomeIndicator.visibility = if (homeActive) View.VISIBLE else View.INVISIBLE
        ivRailHome.imageTintList = ColorStateList.valueOf(if (homeActive) accent else secondary)
        railDrawer.imageTintList = ColorStateList.valueOf(if (drawerOpen) accent else secondary)
        railSettings.imageTintList = ColorStateList.valueOf(if (settingsOpen) accent else secondary)
    }

    private fun preloadInstalledApps() {
        Thread {
            val apps = LauncherAppHelper.getInstalledLaunchableApps(this)
            runOnUiThread {
                cachedApps = apps
                val adapter = AppDrawerAdapter(apps)
                drawerAdapter = adapter
                gridAllApps.adapter = adapter
            }
        }.start()
    }

    private fun showBindAppDialog(slot: String, displayName: String) {
        val apps = if (cachedApps.isNotEmpty()) cachedApps else LauncherAppHelper.getInstalledLaunchableApps(this)
        if (apps.isEmpty()) {
            Toast.makeText(this, "找不到可綁定的應用程式", Toast.LENGTH_SHORT).show()
            return
        }
        val names = apps.map { it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("選擇「$displayName」對應的應用程式")
            .setItems(names) { _, which ->
                val selected = apps[which]
                LauncherAppHelper.saveCustomBinding(this, slot, selected.packageName)
                refreshTileSubtitles()
                Toast.makeText(this, "已將「$displayName」綁定至 ${selected.label}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private inner class AppDrawerAdapter(
        private val items: List<LaunchableApp>
    ) : BaseAdapter() {

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): LaunchableApp = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(parent.context)
                .inflate(R.layout.item_drawer_app, parent, false)
            val app = items[position]
            val root = view.findViewById<LinearLayout>(R.id.drawer_item_root)
            val icon = view.findViewById<ImageView>(R.id.iv_drawer_icon)
            val label = view.findViewById<TextView>(R.id.tv_drawer_label)

            root.setBackgroundResource(if (isDayMode) R.drawable.bg_tesla_tile_day else R.drawable.bg_tesla_tile_night)
            label.setTextColor(if (isDayMode) 0xFF111317.toInt() else 0xFFF2F5FA.toInt())
            icon.setImageDrawable(app.icon)
            label.text = app.label
            return view
        }
    }
}
