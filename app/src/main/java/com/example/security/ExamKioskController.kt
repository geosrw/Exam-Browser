package com.example.security

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.model.LockTaskStatus
import com.example.model.SecuritySettings

object ExamKioskController {

    fun enableExamLock(activity: Activity, settings: SecuritySettings) {
        applyWindowFlags(activity, settings)
        if (settings.hideSystemNavigation) {
            hideSystemBars(activity)
        }
        if (settings.enableScreenPinning) {
            requestScreenPinning(activity)
        }
    }

    fun applyWindowFlags(activity: Activity, settings: SecuritySettings) {
        val window = activity.window
        if (settings.blockScreenshots) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        if (settings.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun hideSystemBars(activity: Activity) {
        val window = activity.window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun showSystemBars(activity: Activity) {
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
    }

    fun requestScreenPinning(activity: Activity): Boolean {
        return try {
            if (getLockTaskStatus(activity) == LockTaskStatus.NONE) {
                activity.startLockTask()
            }
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun disableExamLock(activity: Activity) {
        try {
            if (getLockTaskStatus(activity) != LockTaskStatus.NONE) {
                activity.stopLockTask()
            }
        } catch (_: SecurityException) {
            // Ignored if lock task was already exited by OS
        } catch (_: IllegalStateException) {
            // Ignored if activity is finishing
        }

        val window = activity.window
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        showSystemBars(activity)
    }

    fun getLockTaskStatus(context: Context): LockTaskStatus {
        val activityManager =
            context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return LockTaskStatus.NONE
        return when (activityManager.lockTaskModeState) {
            ActivityManager.LOCK_TASK_MODE_LOCKED -> LockTaskStatus.LOCKED
            ActivityManager.LOCK_TASK_MODE_PINNED -> LockTaskStatus.PINNED
            else -> LockTaskStatus.NONE
        }
    }

    fun triggerSecurityAlertFeedback(context: Context) {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_ALARM, 85)
            toneGen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420)
        } catch (_: RuntimeException) {
            // Audio focus or hardware unavailable
        }

        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager =
                    context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val pattern = longArrayOf(0, 220, 120, 220)
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(longArrayOf(0, 220, 120, 220), -1)
                }
            }
        } catch (_: SecurityException) {
            // Ignored
        }
    }

    fun clearExamWebViewData(webView: WebView?) {
        try {
            webView?.apply {
                stopLoading()
                clearHistory()
                clearCache(true)
                clearFormData()
                loadUrl("about:blank")
            }
            WebStorage.getInstance().deleteAllData()
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        } catch (_: Exception) {
            // Prevent crash if WebView already destroyed
        }
    }
}
