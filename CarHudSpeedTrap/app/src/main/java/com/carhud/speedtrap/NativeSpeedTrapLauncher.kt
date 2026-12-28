package com.carhud.speedtrap

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.widget.Toast

/**
 * 原生神盾測速照相啟動器：支援「水平並列分屏（左半原生神盾）」與「獨立開啟（不並列）」
 * 完全使用原生神盾畫面顯示 GPS 車速與測速照相資訊，不使用舊版 CARHUD 自繪畫面。
 */
object NativeSpeedTrapLauncher {

    fun launchNativeSpeedTrap(activity: Activity, splitHorizontal: Boolean) {
        val targetPkg = SpeedTrapAutoLauncher.findSpeedTrapPackage(activity)
        if (targetPkg.isNullOrEmpty()) {
            Toast.makeText(activity, "未偵測到原生神盾測速 App，請長按卡片手動指定", Toast.LENGTH_LONG).show()
            return
        }

        val launchIntent = activity.packageManager.getLaunchIntentForPackage(targetPkg)
        if (launchIntent == null) {
            Toast.makeText(activity, "無法開啟神盾 App ($targetPkg)", Toast.LENGTH_SHORT).show()
            return
        }

        // 1. 獨立顯示（不並列）：直接開啟原生神盾 App
        if (!splitHorizontal) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            try {
                activity.startActivity(launchIntent)
            } catch (e: Exception) {
                Toast.makeText(activity, "開啟神盾失敗：${e.message}", Toast.LENGTH_SHORT).show()
            }
            return
        }

        // 2. 已經在多視窗 / 分屏模式中：直接啟動至相鄰視窗
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInMultiWindowMode) {
            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            try {
                activity.startActivity(launchIntent)
            } catch (e: Exception) {
                Toast.makeText(activity, "相鄰分屏啟動神盾失敗：${e.message}", Toast.LENGTH_SHORT).show()
            }
            return
        }

        // 3. 若已授權分屏輔助服務：一鍵觸發系統原生水平分屏並於左半啟動原生神盾
        if (SplitScreenAccessibilityService.isConnected()) {
            val ok = SplitScreenAccessibilityService.requestSplitScreenAndLaunch(activity, launchIntent)
            if (ok) {
                Toast.makeText(activity, "正在切換水平分屏顯示原生神盾…", Toast.LENGTH_SHORT).show()
                return
            }
        }

        // 4. 備援：嘗試透過 Freeform 左半邊 Bounds 啟動，失敗則平滑退回直接開啟原生神盾
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )

        val launchedWithBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val dm = DisplayMetrics()
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay.getMetrics(dm)
                val leftWidth = (dm.widthPixels * 0.44f).toInt()
                val opts = ActivityOptions.makeBasic()
                opts.setLaunchBounds(Rect(0, 0, leftWidth, dm.heightPixels))
                activity.startActivity(launchIntent, opts.toBundle())
                true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }

        if (!launchedWithBounds) {
            try {
                activity.startActivity(launchIntent)
            } catch (e: Exception) {
                Toast.makeText(activity, "開啟神盾失敗：${e.message}", Toast.LENGTH_SHORT).show()
                return
            }
        }

        if (!SplitScreenAccessibilityService.isEnabled(activity)) {
            Toast.makeText(activity, "已開啟原生神盾；如需一鍵自動左右分屏，請至設定開啟「分屏輔助權限」", Toast.LENGTH_LONG).show()
        }
    }
}
