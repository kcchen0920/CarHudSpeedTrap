package com.carhud.speedtrap

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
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
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CarLauncherActivity : AppCompatActivity() {

    companion object {
        private const val PREF_NAME = "carhud_prefs"
        private const val KEY_DAY_MODE = "launcher_day_mode"
        private const val KEY_SPEEDTRAP_HORIZONTAL = "launcher_speedtrap_horizontal"
        private const val KEY_BG_ALPHA = "launcher_bg_alpha"
        private const val KEY_CARD_ALPHA = "launcher_card_alpha"
        private const val KEY_WALLPAPER_INDEX = "launcher_wallpaper_index"
        private const val KEY_WALLPAPER_FIT_CENTER = "launcher_wallpaper_fit_center"
        private const val REQ_LOCATION_PERM = 4001
        private val WALLPAPER_RES_IDS = intArrayOf(
            R.drawable.bg_launcher_wallpaper,
            R.drawable.bg_wallpaper_2027_corgi,
            R.drawable.bg_wallpaper_lake_sunset,
            R.drawable.bg_wallpaper_neopark_sketch,
            R.drawable.bg_wallpaper_whale_shark
        )
        private val WALLPAPER_NAMES = arrayOf(
            "全家水族館",
            "2027 柯基煙火",
            "夕陽湖畔",
            "沖繩手繪",
            "鯨鯊大水槽"
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("M月d日 EEEE", Locale.TRADITIONAL_CHINESE)

    private var isDayMode = false
    private var isSpeedTrapEnabled = true
    private var isSpeedTrapHorizontal = true
    private var bgAlphaPercent = 65
    private var cardAlphaPercent = 72
    private var wallpaperIndex = 0
    private var isWallpaperFitCenter = true
    private var hasRequestedLocationOnce = false
    private var currentWallpaperBitmap: Bitmap? = null
    private var currentBlurBitmap: Bitmap? = null
    private var cachedApps: List<LaunchableApp> = emptyList()
    private var drawerAdapter: AppDrawerAdapter? = null

    private lateinit var rootLauncher: FrameLayout
    private lateinit var ivLauncherWallpaperBlur: ImageView
    private lateinit var ivLauncherWallpaper: ImageView
    private lateinit var driverRail: LinearLayout
    private lateinit var colLeftTelemetry: LinearLayout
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

    private lateinit var pillSpeedTrap: LinearLayout
    private lateinit var ivPillSpeedTrap: ImageView
    private lateinit var tvPillSpeedTrap: TextView
    private lateinit var boxSpeedometer: LinearLayout
    private lateinit var tvSpeedValue: TextView
    private lateinit var tvSpeedUnit: TextView
    private lateinit var tvGpsStatus: TextView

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
    private lateinit var tvSetWallpaperLabel: TextView
    private lateinit var tvSetWallpaperVal: TextView
    private lateinit var btnToggleWpFit: Button
    private lateinit var btnNextWallpaper: Button
    private lateinit var wallpaperCards: List<LinearLayout>
    private lateinit var wallpaperThumbs: List<ImageView>
    private lateinit var wallpaperLabels: List<TextView>
    private lateinit var tvSetBgAlphaLabel: TextView
    private lateinit var tvSetBgAlphaVal: TextView
    private lateinit var seekBgAlpha: SeekBar
    private lateinit var tvSetCardAlphaLabel: TextView
    private lateinit var tvSetCardAlphaVal: TextView
    private lateinit var seekCardAlpha: SeekBar
    private lateinit var tvSetLayoutLabel: TextView
    private lateinit var tvSetLayoutSub: TextView
    private lateinit var btnSetToggleLayout: Button
    private lateinit var tvSetOrigLabel: TextView
    private lateinit var tvSetOrigSub: TextView
    private lateinit var btnSwitchOriginalUi: Button
    private lateinit var tvSetBindingHeader: TextView
    private lateinit var btnBindAa: Button
    private lateinit var btnBindMap: Button
    private lateinit var btnBindYoutube: Button
    private lateinit var btnBindMusic: Button
    private lateinit var btnBindFacebook: Button
    private lateinit var btnSetDefaultHome: Button
    private lateinit var btnGrantSplitAccess: Button
    private lateinit var btnOpenConsole: Button
    private lateinit var tvLauncherVersion: TextView
    private lateinit var tvSettingsVersion: TextView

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

    private val gpsSpeedListener: (Int, String) -> Unit = { speed, _ ->
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                tvSpeedValue.text = speed.toString()
                updateGpsStatusLabel()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_car_launcher)
        enableImmersiveMode()
        bindViews()

        val prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        isDayMode = prefs.getBoolean(KEY_DAY_MODE, false)
        isSpeedTrapEnabled = prefs.getBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, true)
        isSpeedTrapHorizontal = prefs.getBoolean(KEY_SPEEDTRAP_HORIZONTAL, false)
        bgAlphaPercent = prefs.getInt(KEY_BG_ALPHA, 65).coerceIn(0, 100)
        cardAlphaPercent = prefs.getInt(KEY_CARD_ALPHA, 72).coerceIn(20, 100)
        wallpaperIndex = prefs.getInt(KEY_WALLPAPER_INDEX, 0).coerceIn(0, WALLPAPER_RES_IDS.lastIndex)
        isWallpaperFitCenter = prefs.getBoolean(KEY_WALLPAPER_FIT_CENTER, true)
        seekBgAlpha.progress = bgAlphaPercent
        seekCardAlpha.progress = cardAlphaPercent - 20

        // 停用舊版 CARHUD 懸浮球，僅使用無框純 GPS 時速顯示，測速照相由原生神盾背景播報
        prefs.edit().putBoolean(BootReceiver.KEY_AUTO_START_HUD, false).apply()
        stopService(Intent(this, TopHudOverlayService::class.java))

        setupListeners()
        applyTheme()
        updateVersionLabels()
        refreshTileSubtitles()
        updateClock()
        updateWifiUi()
        updateNativeSpeedTrapUi()
        updateOriginalLauncherLabel()
        updateMultiWindowLayout()

        loadWallpaperThumbnails()
        preloadInstalledApps()
    }

    private fun bindViews() {
        rootLauncher = findViewById(R.id.root_launcher)
        ivLauncherWallpaperBlur = findViewById(R.id.iv_launcher_wallpaper_blur)
        ivLauncherWallpaper = findViewById(R.id.iv_launcher_wallpaper)
        driverRail = findViewById(R.id.driver_rail)
        colLeftTelemetry = findViewById(R.id.col_left_telemetry)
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

        pillSpeedTrap = findViewById(R.id.pill_speedtrap)
        ivPillSpeedTrap = findViewById(R.id.iv_pill_speedtrap)
        tvPillSpeedTrap = findViewById(R.id.tv_pill_speedtrap)
        boxSpeedometer = findViewById(R.id.box_speedometer)
        tvSpeedValue = findViewById(R.id.tv_speed_value)
        tvSpeedUnit = findViewById(R.id.tv_speed_unit)
        tvGpsStatus = findViewById(R.id.tv_gps_status)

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
        tvSetWallpaperLabel = findViewById(R.id.tv_set_wallpaper_label)
        tvSetWallpaperVal = findViewById(R.id.tv_set_wallpaper_val)
        btnToggleWpFit = findViewById(R.id.btn_toggle_wp_fit)
        btnNextWallpaper = findViewById(R.id.btn_next_wallpaper)
        wallpaperCards = listOf(
            findViewById(R.id.card_wp_0),
            findViewById(R.id.card_wp_1),
            findViewById(R.id.card_wp_2),
            findViewById(R.id.card_wp_3),
            findViewById(R.id.card_wp_4)
        )
        wallpaperThumbs = listOf(
            findViewById(R.id.iv_wp_thumb_0),
            findViewById(R.id.iv_wp_thumb_1),
            findViewById(R.id.iv_wp_thumb_2),
            findViewById(R.id.iv_wp_thumb_3),
            findViewById(R.id.iv_wp_thumb_4)
        )
        wallpaperLabels = listOf(
            findViewById(R.id.tv_wp_name_0),
            findViewById(R.id.tv_wp_name_1),
            findViewById(R.id.tv_wp_name_2),
            findViewById(R.id.tv_wp_name_3),
            findViewById(R.id.tv_wp_name_4)
        )
        tvSetBgAlphaLabel = findViewById(R.id.tv_set_bg_alpha_label)
        tvSetBgAlphaVal = findViewById(R.id.tv_set_bg_alpha_val)
        seekBgAlpha = findViewById(R.id.seek_bg_alpha)
        tvSetCardAlphaLabel = findViewById(R.id.tv_set_card_alpha_label)
        tvSetCardAlphaVal = findViewById(R.id.tv_set_card_alpha_val)
        seekCardAlpha = findViewById(R.id.seek_card_alpha)
        tvSetLayoutLabel = findViewById(R.id.tv_set_layout_label)
        tvSetLayoutSub = findViewById(R.id.tv_set_layout_sub)
        btnSetToggleLayout = findViewById(R.id.btn_set_toggle_layout)
        tvSetOrigLabel = findViewById(R.id.tv_set_orig_label)
        tvSetOrigSub = findViewById(R.id.tv_set_orig_sub)
        btnSwitchOriginalUi = findViewById(R.id.btn_switch_original_ui)
        tvSetBindingHeader = findViewById(R.id.tv_set_binding_header)
        btnBindAa = findViewById(R.id.btn_bind_aa)
        btnBindMap = findViewById(R.id.btn_bind_map)
        btnBindYoutube = findViewById(R.id.btn_bind_youtube)
        btnBindMusic = findViewById(R.id.btn_bind_music)
        btnBindFacebook = findViewById(R.id.btn_bind_facebook)
        btnSetDefaultHome = findViewById(R.id.btn_set_default_home)
        btnGrantSplitAccess = findViewById(R.id.btn_grant_split_access)
        btnOpenConsole = findViewById(R.id.btn_open_console)
        tvLauncherVersion = findViewById(R.id.tv_launcher_version)
        tvSettingsVersion = findViewById(R.id.tv_settings_version)
    }

    private fun setupListeners() {
        val railHomeView = findViewById<View>(R.id.rail_home)
        railHomeView.setOnClickListener { closeOverlays() }
        railHomeView.setOnLongClickListener {
            switchBackToOriginalUi()
            true
        }
        railAa.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_AA) }
        railMap.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_MAP) }
        railMusic.setOnClickListener { LauncherAppHelper.launchSlot(this, LauncherAppHelper.SLOT_MUSIC) }

        railTheme.setOnClickListener { toggleDayNightMode() }
        railTheme.setOnLongClickListener {
            selectWallpaper((wallpaperIndex + 1) % WALLPAPER_RES_IDS.size, showToast = true)
            true
        }
        railDrawer.setOnClickListener { toggleOverlay(overlayDrawer) }
        railSettings.setOnClickListener { toggleOverlay(overlaySettings) }

        // Compact Native SpeedTrap Pill (tap = open native SpeedTrap, long-press = toggle ON/OFF)
        pillSpeedTrap.setOnClickListener { onLaunchNativeSpeedTrapClicked() }
        pillSpeedTrap.setOnLongClickListener {
            toggleSpeedTrapModule()
            true
        }

        // Frameless GPS Speedometer (tap = request permission or refresh GPS signal info)
        boxSpeedometer.setOnClickListener {
            if (!hasLocationPermission()) {
                hasRequestedLocationOnce = true
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    REQ_LOCATION_PERM
                )
            } else {
                GpsSpeedManager.startListening(this)
                Toast.makeText(this, "GPS 來源：${GpsSpeedManager.lastSpeedSource}", Toast.LENGTH_SHORT).show()
                updateGpsStatusLabel()
            }
        }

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
        btnToggleWpFit.setOnClickListener {
            isWallpaperFitCenter = !isWallpaperFitCenter
            getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_WALLPAPER_FIT_CENTER, isWallpaperFitCenter)
                .apply()
            applyWallpaperFitMode()
            Toast.makeText(
                this,
                if (isWallpaperFitCenter) "已切換：完整不裁切（柔焦延伸）" else "已切換：滿版填滿",
                Toast.LENGTH_SHORT
            ).show()
        }
        btnNextWallpaper.setOnClickListener {
            selectWallpaper((wallpaperIndex + 1) % WALLPAPER_RES_IDS.size, showToast = true)
        }
        wallpaperCards.forEachIndexed { index, card ->
            card.setOnClickListener { selectWallpaper(index, showToast = true) }
        }
        btnSetToggleLayout.setOnClickListener { toggleSpeedTrapLayoutMode() }
        btnSetToggleLayout.setOnLongClickListener {
            showBindNativeSpeedTrapDialog()
            true
        }

        seekBgAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                bgAlphaPercent = progress.coerceIn(0, 100)
                applyWallpaperAndCardOpacity()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                overlaySettings.setBackgroundColor(if (isDayMode) 0x88F1F3F6.toInt() else 0x880E1014.toInt())
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                overlaySettings.setBackgroundColor(if (isDayMode) 0xF0F1F3F6.toInt() else 0xEB0E1014.toInt())
                getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(KEY_BG_ALPHA, bgAlphaPercent)
                    .apply()
            }
        })

        seekCardAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                cardAlphaPercent = (20 + progress).coerceIn(20, 100)
                applyWallpaperAndCardOpacity()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                overlaySettings.setBackgroundColor(if (isDayMode) 0x88F1F3F6.toInt() else 0x880E1014.toInt())
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                overlaySettings.setBackgroundColor(if (isDayMode) 0xF0F1F3F6.toInt() else 0xEB0E1014.toInt())
                getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(KEY_CARD_ALPHA, cardAlphaPercent)
                    .apply()
            }
        })
        btnSwitchOriginalUi.setOnClickListener { switchBackToOriginalUi() }
        btnSwitchOriginalUi.setOnLongClickListener {
            showChooseOriginalLauncherDialog()
            true
        }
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

        btnGrantSplitAccess.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                Toast.makeText(this, "請找到並開啟「極簡車機分屏輔助」，即可一鍵水平分屏顯示原生神盾", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(this, "無法開啟無障礙設定", Toast.LENGTH_SHORT).show()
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
        handler.post(clockTicker)
        startGpsSpeedIfPermitted(requestIfMissing = !hasRequestedLocationOnce)
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
        val prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        isSpeedTrapEnabled = prefs.getBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, true)
        isSpeedTrapHorizontal = prefs.getBoolean(KEY_SPEEDTRAP_HORIZONTAL, false)
        tvSpeedValue.text = GpsSpeedManager.currentGpsSpeed.toString()
        updateGpsStatusLabel()
        refreshTileSubtitles()
        updateWifiUi()
        updateNativeSpeedTrapUi()
        updateOriginalLauncherLabel()
        updateMultiWindowLayout()
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(clockTicker)
        GpsSpeedManager.removeSpeedListener(gpsSpeedListener)
        GpsSpeedManager.stopListening()
        try {
            unregisterReceiver(wifiReceiver)
        } catch (_: Exception) {
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION_PERM) {
            if (hasLocationPermission()) {
                startGpsSpeedIfPermitted(requestIfMissing = false)
            } else {
                updateGpsStatusLabel()
                Toast.makeText(this, "未授權定位權限，點選時速數字可重新授權", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun startGpsSpeedIfPermitted(requestIfMissing: Boolean) {
        if (hasLocationPermission()) {
            GpsSpeedManager.addSpeedListener(gpsSpeedListener)
            GpsSpeedManager.startListening(this)
            tvSpeedValue.text = GpsSpeedManager.currentGpsSpeed.toString()
            updateGpsStatusLabel()
        } else {
            updateGpsStatusLabel()
            if (requestIfMissing) {
                hasRequestedLocationOnce = true
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    REQ_LOCATION_PERM
                )
            }
        }
    }

    private fun updateGpsStatusLabel() {
        tvGpsStatus.text = when {
            !hasLocationPermission() -> "點選此處授權 GPS 定位"
            GpsSpeedManager.isGpsActive -> "GPS 即時車速"
            else -> "等待 GPS 定位訊號…"
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        updateMultiWindowLayout()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateMultiWindowLayout()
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
    }

    private fun updateMultiWindowLayout() {
        val inMulti = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) isInMultiWindowMode else false
        val narrowWidth = resources.configuration.screenWidthDp < 640
        val compactSplit = inMulti || narrowWidth
        colLeftTelemetry.visibility = if (compactSplit) View.GONE else View.VISIBLE
        dividerColumn.visibility = if (compactSplit) View.GONE else View.VISIBLE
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
        updateNativeSpeedTrapUi()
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
        val subtleBg = if (isDayMode) R.drawable.bg_tesla_btn_subtle_day else R.drawable.bg_tesla_btn_subtle_night

        rootLauncher.setBackgroundColor(bgScreen)
        driverRail.setBackgroundColor(bgRail)
        overlayDrawer.setBackgroundColor(bgOverlay)
        overlaySettings.setBackgroundColor(bgOverlay)

        dividerRail.setBackgroundColor(dividerColor)
        dividerMedia.setBackgroundColor(dividerColor)
        dividerColumn.setBackgroundColor(dividerColor)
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

        val shadowColor = if (isDayMode) 0xB3FFFFFF.toInt() else 0xCC000000.toInt()
        tvSpeedValue.setTextColor(textPrimary)
        tvSpeedValue.setShadowLayer(10f, 0f, 2f, shadowColor)
        tvSpeedUnit.setTextColor(textSecondary)
        tvSpeedUnit.setShadowLayer(6f, 0f, 1f, shadowColor)
        tvGpsStatus.setTextColor(textSecondary)
        tvGpsStatus.setShadowLayer(6f, 0f, 1f, shadowColor)
        tvClockTime.setTextColor(textPrimary)
        tvClockTime.setShadowLayer(6f, 0f, 1f, shadowColor)
        tvClockDate.setTextColor(textSecondary)
        tvClockDate.setShadowLayer(6f, 0f, 1f, shadowColor)
        tvStatusWifi.setShadowLayer(6f, 0f, 1f, shadowColor)
        tvMediaLabel.setTextColor(textPrimary)
        tvMediaLabel.setShadowLayer(6f, 0f, 1f, shadowColor)
        tvMediaSub.setTextColor(textSecondary)
        tvMediaSub.setShadowLayer(6f, 0f, 1f, shadowColor)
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
        tvSetBgAlphaLabel.setTextColor(textPrimary)
        tvSetBgAlphaVal.setTextColor(accent)
        tvSetCardAlphaLabel.setTextColor(textPrimary)
        tvSetCardAlphaVal.setTextColor(accent)
        seekBgAlpha.progressTintList = accentTint
        seekBgAlpha.thumbTintList = accentTint
        seekCardAlpha.progressTintList = accentTint
        seekCardAlpha.thumbTintList = accentTint
        tvSetLayoutLabel.setTextColor(textPrimary)
        tvSetLayoutLabel.text = "原生神盾顯示模式"
        tvSetLayoutSub.setTextColor(textSecondary)
        btnSetToggleLayout.setBackgroundResource(tileBg)
        btnSetToggleLayout.setTextColor(textPrimary)
        tvSetOrigLabel.setTextColor(textPrimary)
        tvSetOrigSub.setTextColor(textSecondary)
        btnSwitchOriginalUi.setBackgroundResource(tileFeaturedBg)
        btnSwitchOriginalUi.setTextColor(textPrimary)
        tvSetBindingHeader.setTextColor(textSecondary)

        listOf(btnBindAa, btnBindMap, btnBindYoutube, btnBindMusic, btnBindFacebook, btnOpenConsole).forEach { btn ->
            btn.setBackgroundResource(tileBg)
            btn.setTextColor(textPrimary)
        }
        btnSetDefaultHome.setBackgroundResource(tileFeaturedBg)
        btnSetDefaultHome.setTextColor(textPrimary)
        btnGrantSplitAccess.setBackgroundResource(tileFeaturedBg)
        btnGrantSplitAccess.setTextColor(textPrimary)
        tvLauncherVersion.setTextColor(textTertiary)
        tvSettingsVersion.setTextColor(textTertiary)

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        applyWallpaperSelection()
        applyWallpaperAndCardOpacity()
    }

    private fun selectWallpaper(index: Int, showToast: Boolean) {
        wallpaperIndex = index.coerceIn(0, WALLPAPER_RES_IDS.lastIndex)
        val editor = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_WALLPAPER_INDEX, wallpaperIndex)

        if (bgAlphaPercent == 0) {
            bgAlphaPercent = 65
            seekBgAlpha.progress = 65
            editor.putInt(KEY_BG_ALPHA, bgAlphaPercent)
        }
        editor.apply()

        applyWallpaperSelection()
        applyWallpaperAndCardOpacity()
        if (showToast) {
            Toast.makeText(this, "已切換桌布：${WALLPAPER_NAMES[wallpaperIndex]}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyWallpaperSelection() {
        val safeIdx = wallpaperIndex.coerceIn(0, WALLPAPER_RES_IDS.lastIndex)
        val resId = WALLPAPER_RES_IDS[safeIdx]
        val newBmp = try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(resources, resId, opts)
        } catch (_: Throwable) {
            null
        }
        if (newBmp != null) {
            ivLauncherWallpaper.setImageBitmap(newBmp)
            currentWallpaperBitmap = newBmp
            val blurBmp = createSoftBlurBitmap(newBmp)
            ivLauncherWallpaperBlur.setImageBitmap(blurBmp)
            currentBlurBitmap = blurBmp
        } else {
            ivLauncherWallpaper.setImageResource(resId)
            ivLauncherWallpaperBlur.setImageDrawable(null)
            currentWallpaperBitmap = null
            currentBlurBitmap = null
        }

        val textPrimary = if (isDayMode) 0xFF111317.toInt() else 0xFFF2F5FA.toInt()
        val textSecondary = if (isDayMode) 0xFF5B6472.toInt() else 0xFF98A2B3.toInt()
        val accent = if (isDayMode) 0xFF2D3A4F.toInt() else 0xFFDCE4F2.toInt()
        val normalCardBg = if (isDayMode) R.drawable.bg_tesla_tile_day else R.drawable.bg_tesla_tile_night
        val selectedCardBg = if (isDayMode) R.drawable.bg_tesla_wp_selected_day else R.drawable.bg_tesla_wp_selected_night

        tvSetWallpaperLabel.setTextColor(textPrimary)
        tvSetWallpaperVal.setTextColor(textSecondary)
        tvSetWallpaperVal.text = "目前：${WALLPAPER_NAMES[safeIdx]}"
        btnNextWallpaper.setBackgroundResource(normalCardBg)
        btnNextWallpaper.setTextColor(textPrimary)

        wallpaperCards.forEachIndexed { index, card ->
            val selected = index == safeIdx
            card.setBackgroundResource(if (selected) selectedCardBg else normalCardBg)
            val label = wallpaperLabels.getOrNull(index)
            label?.setTextColor(if (selected) accent else textSecondary)
            label?.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
        }
        applyWallpaperFitMode()
    }

    private fun applyWallpaperFitMode() {
        val textPrimary = if (isDayMode) 0xFF111317.toInt() else 0xFFF2F5FA.toInt()
        val normalCardBg = if (isDayMode) R.drawable.bg_tesla_tile_day else R.drawable.bg_tesla_tile_night
        ivLauncherWallpaper.scaleType = if (isWallpaperFitCenter) {
            ImageView.ScaleType.FIT_CENTER
        } else {
            ImageView.ScaleType.CENTER_CROP
        }
        ivLauncherWallpaperBlur.visibility = if (isWallpaperFitCenter && bgAlphaPercent > 0) {
            View.VISIBLE
        } else {
            View.GONE
        }
        btnToggleWpFit.text = if (isWallpaperFitCenter) "完整不裁切" else "滿版填滿"
        btnToggleWpFit.setBackgroundResource(normalCardBg)
        btnToggleWpFit.setTextColor(textPrimary)
    }

    private fun createSoftBlurBitmap(src: Bitmap): Bitmap {
        val smallW = 96
        val smallH = 40
        val tiny = Bitmap.createScaledBitmap(src, smallW, smallH, true)
        val pixels = IntArray(smallW * smallH)
        tiny.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        val blurred = IntArray(pixels.size)
        for (y in 0 until smallH) {
            for (x in 0 until smallW) {
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dy in -2..2) {
                    val ny = (y + dy).coerceIn(0, smallH - 1)
                    val row = ny * smallW
                    for (dx in -2..2) {
                        val nx = (x + dx).coerceIn(0, smallW - 1)
                        val c = pixels[row + nx]
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                        count++
                    }
                }
                blurred[y * smallW + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
            }
        }
        val outSmall = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        outSmall.setPixels(blurred, 0, smallW, 0, 0, smallW, smallH)
        val result = Bitmap.createScaledBitmap(outSmall, 240, 100, true)
        if (tiny !== src) tiny.recycle()
        if (outSmall !== result) outSmall.recycle()
        return result
    }

    private fun loadWallpaperThumbnails() {
        Thread {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 8
                inScaled = false
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val thumbs = WALLPAPER_RES_IDS.map { resId ->
                try {
                    BitmapFactory.decodeResource(resources, resId, opts)
                } catch (_: Throwable) {
                    null
                }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                thumbs.forEachIndexed { idx, bmp ->
                    val iv = wallpaperThumbs.getOrNull(idx) ?: return@forEachIndexed
                    if (bmp != null) {
                        iv.setImageBitmap(bmp)
                    }
                }
            }
        }.start()
    }

    private fun applyWallpaperAndCardOpacity() {
        val alphaFloat = bgAlphaPercent / 100f
        ivLauncherWallpaper.alpha = alphaFloat
        ivLauncherWallpaper.visibility = if (bgAlphaPercent <= 0) View.GONE else View.VISIBLE
        ivLauncherWallpaperBlur.alpha = alphaFloat
        ivLauncherWallpaperBlur.visibility = if (isWallpaperFitCenter && bgAlphaPercent > 0) View.VISIBLE else View.GONE
        tvSetBgAlphaVal.text = if (bgAlphaPercent == 0) "0%（純色底）" else "$bgAlphaPercent%"
        tvSetCardAlphaVal.text = "$cardAlphaPercent%"

        val cardAlphaByte = (cardAlphaPercent * 255 / 100).coerceIn(51, 255)
        listOf<View>(
            tileAa, tileMap, tileWifi, tileYoutube, tileMusic, tileFacebook, pillSpeedTrap
        ).forEach { view ->
            view.background?.mutate()?.alpha = cardAlphaByte
        }

        val railAlphaByte = (cardAlphaPercent * 255 / 100).coerceIn(70, 255)
        val railColor = if (isDayMode) {
            Color.argb(railAlphaByte, 0xE5, 0xE9, 0xF0)
        } else {
            Color.argb(railAlphaByte, 0x0C, 0x0E, 0x12)
        }
        driverRail.setBackgroundColor(railColor)
    }

    private fun updateVersionLabels() {
        try {
            val info = packageManager.getPackageInfo(packageName, 0)
            val versionName = info.versionName ?: "2.5.0"
            val buildCode = PackageInfoCompat.getLongVersionCode(info)
            tvLauncherVersion.text = "v$versionName"
            tvSettingsVersion.text = "Tesla 極簡車機桌面 · v$versionName (Build $buildCode)"
        } catch (_: Exception) {
            tvLauncherVersion.text = "v2.5.0"
            tvSettingsVersion.text = "Tesla 極簡車機桌面 · v2.5.0"
        }
    }

    private fun updateOriginalLauncherLabel() {
        val label = LauncherAppHelper.getOriginalLauncherLabel(this)
        tvSetOrigSub.text = "目標：$label · 長按可指定，或長按左側 Home 鍵切回"
    }

    private fun switchBackToOriginalUi() {
        closeOverlays()
        LauncherAppHelper.launchOriginalLauncher(this)
    }

    private fun showChooseOriginalLauncherDialog() {
        val launchers = LauncherAppHelper.getOtherHomeLaunchers(this)
        if (launchers.isEmpty()) {
            Toast.makeText(this, "未偵測到其他可用的車機桌面", Toast.LENGTH_SHORT).show()
            return
        }
        val names = launchers.map { info ->
            if (info.isSystemApp) "${info.label} (系統)" else info.label
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("選擇要切回的原始車機介面")
            .setItems(names) { _, which ->
                val selected = launchers[which]
                LauncherAppHelper.saveOriginalLauncher(this, selected)
                updateOriginalLauncherLabel()
                Toast.makeText(this, "已設定原始介面：${selected.label}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun toggleSpeedTrapLayoutMode() {
        isSpeedTrapHorizontal = !isSpeedTrapHorizontal
        getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SPEEDTRAP_HORIZONTAL, isSpeedTrapHorizontal)
            .apply()
        updateNativeSpeedTrapUi()
        Toast.makeText(
            this,
            if (isSpeedTrapHorizontal) "已切換為水平並列分屏（左半原生神盾）" else "已切換為獨立顯示（不並列）",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun toggleSpeedTrapModule() {
        isSpeedTrapEnabled = !isSpeedTrapEnabled
        getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, isSpeedTrapEnabled)
            .putBoolean(BootReceiver.KEY_AUTO_START_HUD, false)
            .apply()

        stopService(Intent(this, TopHudOverlayService::class.java))

        if (isSpeedTrapEnabled) {
            NativeSpeedTrapLauncher.launchNativeSpeedTrap(this, isSpeedTrapHorizontal)
        } else {
            Toast.makeText(this, "已關閉自動啟動原生神盾", Toast.LENGTH_SHORT).show()
        }

        updateNativeSpeedTrapUi()
    }

    private fun onLaunchNativeSpeedTrapClicked() {
        if (!isSpeedTrapEnabled) {
            isSpeedTrapEnabled = true
            getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(BootReceiver.KEY_AUTO_START_SPEEDTRAP, true)
                .putBoolean(BootReceiver.KEY_AUTO_START_HUD, false)
                .apply()
            updateNativeSpeedTrapUi()
        }
        NativeSpeedTrapLauncher.launchNativeSpeedTrap(this, isSpeedTrapHorizontal)
    }

    private fun updateNativeSpeedTrapUi() {
        val textPrimary = if (isDayMode) 0xFF111317.toInt() else 0xFFF2F5FA.toInt()
        val textSecondary = if (isDayMode) 0xFF5B6472.toInt() else 0xFF98A2B3.toInt()
        val textTertiary = if (isDayMode) 0xFF848E9C.toInt() else 0xFF667085.toInt()
        val accent = if (isDayMode) 0xFF2D3A4F.toInt() else 0xFFDCE4F2.toInt()

        tvSetLayoutSub.text = if (isSpeedTrapHorizontal) {
            "目前：水平並列分屏（長按可指定神盾 App）"
        } else {
            "目前：獨立開啟原生神盾（長按可指定神盾 App）"
        }

        pillSpeedTrap.setBackgroundResource(if (isDayMode) R.drawable.bg_tesla_tile_day else R.drawable.bg_tesla_tile_night)
        pillSpeedTrap.background?.mutate()?.alpha = (cardAlphaPercent * 255 / 100).coerceIn(51, 255)
        if (!isSpeedTrapEnabled) {
            pillSpeedTrap.alpha = 0.65f
            ivPillSpeedTrap.imageTintList = ColorStateList.valueOf(textTertiary)
            tvPillSpeedTrap.setTextColor(textSecondary)
            tvPillSpeedTrap.text = "神盾 OFF"
        } else {
            pillSpeedTrap.alpha = 1f
            ivPillSpeedTrap.imageTintList = ColorStateList.valueOf(accent)
            tvPillSpeedTrap.setTextColor(textPrimary)
            tvPillSpeedTrap.text = "神盾 ON"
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

    private fun showBindNativeSpeedTrapDialog() {
        val apps = if (cachedApps.isNotEmpty()) cachedApps else LauncherAppHelper.getInstalledLaunchableApps(this)
        if (apps.isEmpty()) {
            Toast.makeText(this, "找不到可指定的應用程式", Toast.LENGTH_SHORT).show()
            return
        }
        val names = apps.map { it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("指定原生神盾測速照相 App")
            .setItems(names) { _, which ->
                val selected = apps[which]
                getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(SpeedTrapAutoLauncher.KEY_CUSTOM_SPEEDTRAP_PKG, selected.packageName)
                    .apply()
                Toast.makeText(this, "已綁定原生神盾：${selected.label}", Toast.LENGTH_SHORT).show()
                updateNativeSpeedTrapUi()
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
