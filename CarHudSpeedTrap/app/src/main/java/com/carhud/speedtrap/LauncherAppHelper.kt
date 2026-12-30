package com.carhud.speedtrap

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val icon: Drawable
)

data class OriginalLauncherInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val isSystemApp: Boolean
)

object LauncherAppHelper {

    private const val PREF_NAME = "carhud_prefs"

    const val SLOT_AA = "aa"
    const val SLOT_MAP = "map"
    const val SLOT_YOUTUBE = "youtube"
    const val SLOT_MUSIC = "music"
    const val SLOT_FACEBOOK = "facebook"

    const val KEY_AA_PKG = "custom_aa_pkg"
    const val KEY_MAP_PKG = "custom_map_pkg"
    const val KEY_YOUTUBE_PKG = "custom_youtube_pkg"
    const val KEY_MUSIC_PKG = "custom_music_pkg"
    const val KEY_FACEBOOK_PKG = "custom_facebook_pkg"
    const val KEY_ORIGINAL_LAUNCHER_PKG = "custom_original_launcher_pkg"
    const val KEY_ORIGINAL_LAUNCHER_ACTIVITY = "custom_original_launcher_activity"

    private val KNOWN_MAP_PACKAGES = listOf(
        "com.google.android.apps.maps",
        "com.kingwaytek.naviking",
        "com.kingwaytek.naviking.n5",
        "com.waze",
        "com.polstar.naviking",
        "com.papago.m11"
    )

    private val KNOWN_YOUTUBE_PACKAGES = listOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "com.teamsmart.videomanager.tv",
        "com.liskovsoft.smarttubetv.beta",
        "com.liskovsoft.videomanager"
    )

    private val KNOWN_MUSIC_PACKAGES = listOf(
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.skysoft.kkbox.android",
        "com.apple.android.music",
        "com.spotify.lite"
    )

    private val KNOWN_FACEBOOK_PACKAGES = listOf(
        "com.facebook.katana",
        "com.facebook.lite"
    )

    private fun prefKeyForSlot(slot: String): String? = when (slot) {
        SLOT_AA -> KEY_AA_PKG
        SLOT_MAP -> KEY_MAP_PKG
        SLOT_YOUTUBE -> KEY_YOUTUBE_PKG
        SLOT_MUSIC -> KEY_MUSIC_PKG
        SLOT_FACEBOOK -> KEY_FACEBOOK_PKG
        else -> null
    }

    private fun fallbackPackagesForSlot(slot: String): List<String> = when (slot) {
        SLOT_MAP -> KNOWN_MAP_PACKAGES
        SLOT_YOUTUBE -> KNOWN_YOUTUBE_PACKAGES
        SLOT_MUSIC -> KNOWN_MUSIC_PACKAGES
        SLOT_FACEBOOK -> KNOWN_FACEBOOK_PACKAGES
        else -> emptyList()
    }

    private fun defaultSubtitleForSlot(slot: String): String = when (slot) {
        SLOT_AA -> "自動偵測 / 投屏"
        SLOT_MAP -> "Google Maps"
        SLOT_YOUTUBE -> "YouTube"
        SLOT_MUSIC -> "Spotify / 音樂"
        SLOT_FACEBOOK -> "Facebook"
        else -> ""
    }

    private fun resolvePackageForSlot(context: Context, slot: String): String? {
        val pm = context.packageManager
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val key = prefKeyForSlot(slot)
        if (key != null) {
            val customPkg = prefs.getString(key, null)
            if (!customPkg.isNullOrEmpty() && pm.getLaunchIntentForPackage(customPkg) != null) {
                return customPkg
            }
        }
        for (pkg in fallbackPackagesForSlot(slot)) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                return pkg
            }
        }
        return null
    }

    fun getBoundAppLabel(context: Context, slot: String): String {
        val pkg = resolvePackageForSlot(context, slot) ?: return defaultSubtitleForSlot(slot)
        return try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            defaultSubtitleForSlot(slot)
        }
    }

    fun saveCustomBinding(context: Context, slot: String, packageName: String) {
        val key = prefKeyForSlot(slot) ?: return
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, packageName)
            .apply()
    }

    fun launchSlot(context: Context, slot: String) {
        if (slot == SLOT_AA) {
            QuickSwitchHelper.launchAndroidAuto(context)
            return
        }

        val targetPkg = resolvePackageForSlot(context, slot)
        if (targetPkg != null) {
            launchPackage(context, targetPkg)
            return
        }

        val slotName = when (slot) {
            SLOT_MAP -> "地圖導航"
            SLOT_YOUTUBE -> "YouTube"
            SLOT_MUSIC -> "音樂"
            SLOT_FACEBOOK -> "Facebook"
            else -> slot
        }
        Toast.makeText(context, "尚未找到「$slotName」應用，長按卡片可手動綁定", Toast.LENGTH_LONG).show()
    }

    fun launchPackage(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(packageName) ?: run {
            Toast.makeText(context, "無法開啟此應用 ($packageName)", Toast.LENGTH_SHORT).show()
            return false
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Toast.makeText(context, "啟動失敗：${e.message}", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun getInstalledLaunchableApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val seen = HashSet<String>()
        val result = ArrayList<LaunchableApp>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = try {
                info.loadLabel(pm).toString()
            } catch (e: Exception) {
                pkg
            }
            val icon = try {
                info.loadIcon(pm)
            } catch (e: Exception) {
                pm.defaultActivityIcon
            }
            result.add(LaunchableApp(label = label, packageName = pkg, icon = icon))
        }
        return result.sortedBy { it.label.lowercase() }
    }

    fun dispatchMediaKey(context: Context, keyCode: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val eventTime = SystemClock.uptimeMillis()
        try {
            val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
            audioManager.dispatchMediaKeyEvent(downEvent)
            val upEvent = KeyEvent(eventTime, eventTime + 20, KeyEvent.ACTION_UP, keyCode, 0)
            audioManager.dispatchMediaKeyEvent(upEvent)
        } catch (e: Exception) {
            Toast.makeText(context, "媒體鍵送出失敗", Toast.LENGTH_SHORT).show()
        }
    }

    fun getOtherHomeLaunchers(context: Context): List<OriginalLauncherInfo> {
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfos = pm.queryIntentActivities(homeIntent, 0)
        val seen = HashSet<String>()
        val result = ArrayList<OriginalLauncherInfo>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName ?: continue
            val act = info.activityInfo.name ?: continue
            if (pkg == context.packageName || pkg == "android") continue
            val key = "$pkg/$act"
            if (!seen.add(key)) continue
            val isSys = (info.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val label = try {
                info.loadLabel(pm).toString()
            } catch (_: Exception) {
                pkg
            }
            result.add(
                OriginalLauncherInfo(
                    label = label,
                    packageName = pkg,
                    activityName = act,
                    isSystemApp = isSys
                )
            )
        }
        return result.sortedWith(compareByDescending<OriginalLauncherInfo> { it.isSystemApp }.thenBy { it.label.lowercase() })
    }

    fun saveOriginalLauncher(context: Context, info: OriginalLauncherInfo) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ORIGINAL_LAUNCHER_PKG, info.packageName)
            .putString(KEY_ORIGINAL_LAUNCHER_ACTIVITY, info.activityName)
            .apply()
    }

    fun resolveOriginalLauncher(context: Context): OriginalLauncherInfo? {
        val others = getOtherHomeLaunchers(context)
        if (others.isEmpty()) return null
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val savedPkg = prefs.getString(KEY_ORIGINAL_LAUNCHER_PKG, null)
        val savedAct = prefs.getString(KEY_ORIGINAL_LAUNCHER_ACTIVITY, null)
        if (!savedPkg.isNullOrEmpty() && !savedAct.isNullOrEmpty()) {
            val exact = others.firstOrNull { it.packageName == savedPkg && it.activityName == savedAct }
            if (exact != null) return exact
        }
        if (!savedPkg.isNullOrEmpty()) {
            val byPkg = others.firstOrNull { it.packageName == savedPkg }
            if (byPkg != null) return byPkg
        }
        return others.firstOrNull { it.isSystemApp } ?: others.first()
    }

    fun getOriginalLauncherLabel(context: Context): String {
        return resolveOriginalLauncher(context)?.label ?: "自動偵測原廠桌面"
    }

    fun launchOriginalLauncher(context: Context): Boolean {
        val target = resolveOriginalLauncher(context)
        if (target == null) {
            Toast.makeText(context, "未偵測到其他桌面，已開啟系統預設桌面設定", Toast.LENGTH_LONG).show()
            try {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    return false
                }
            }
            return false
        }

        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            component = ComponentName(target.packageName, target.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        return try {
            context.startActivity(homeIntent)
            Toast.makeText(context, "已切回：${target.label}", Toast.LENGTH_SHORT).show()
            true
        } catch (_: Exception) {
            val fallback = context.packageManager.getLaunchIntentForPackage(target.packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(fallback)
                    Toast.makeText(context, "已切回：${target.label}", Toast.LENGTH_SHORT).show()
                    return true
                } catch (_: Exception) {
                }
            }
            Toast.makeText(context, "無法直接啟動 ${target.label}，已開啟系統桌面設定", Toast.LENGTH_LONG).show()
            try {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
            false
        }
    }
}
