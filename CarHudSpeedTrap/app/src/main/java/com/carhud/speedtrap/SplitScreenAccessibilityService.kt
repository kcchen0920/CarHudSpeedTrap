package com.carhud.speedtrap

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * 輕量無障礙分屏輔助服務：僅用於一鍵觸發系統原生的水平分屏並啟動原生神盾測速照相
 */
class SplitScreenAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "SplitScreenAccess"

        @Volatile
        var instance: SplitScreenAccessibilityService? = null

        fun isConnected(): Boolean = instance != null

        fun isEnabled(context: Context): Boolean {
            return try {
                val expected = "${context.packageName}/${SplitScreenAccessibilityService::class.java.name}"
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                enabled.contains(expected, ignoreCase = true) ||
                    enabled.contains(SplitScreenAccessibilityService::class.java.simpleName, ignoreCase = true)
            } catch (_: Exception) {
                false
            }
        }

        fun requestSplitScreenAndLaunch(context: Context, targetIntent: Intent): Boolean {
            val service = instance ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val triggered = try {
                    service.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                } catch (e: Exception) {
                    Log.w(TAG, "GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN 失敗: ${e.message}")
                    false
                }
                if (triggered) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        try {
                            targetIntent.addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                            context.startActivity(targetIntent)
                        } catch (e: Exception) {
                            Log.w(TAG, "分屏啟動原生神盾失敗: ${e.message}")
                        }
                    }, 420L)
                }
                triggered
            } else {
                false
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.i(TAG, "✓ 分屏輔助服務已連線")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 僅提供 GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN，不讀取螢幕內容
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}
