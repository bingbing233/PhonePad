package com.abeing.phonepad.ui

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val PREFS_NAME = "phonepad_prefs"
private const val KEY_HAPTIC_ENABLED = "haptic_enabled"

/**
 * 震动反馈控制器。
 *  - keyPress()：按键按下，一次短促震动
 *  - stickTick()：摇杆拖动，按节流节奏轻震，强度随偏离量变化
 *  - enabled：开关状态，持久化到 SharedPreferences
 */
class HapticController(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appContext.getSystemService(VibratorManager::class.java))?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Vibrator::class.java)
        }

    var enabled by mutableStateOf(prefs.getBoolean(KEY_HAPTIC_ENABLED, true))
        private set

    private var lastStickMs = 0L

    fun toggle() {
        enabled = !enabled
        prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply()
        if (enabled) keyPress()
    }

    /** 按键按下：短促震动 */
    fun keyPress() {
        if (!enabled) return
        vibrate(KEY_MS, KEY_AMPLITUDE)
    }

    /** 摇杆拖动：节流轻震，intensity 为 0..1 的偏离量 */
    fun stickTick(intensity: Float) {
        if (!enabled || intensity <= STICK_MIN_INTENSITY) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastStickMs < STICK_INTERVAL_MS) return
        lastStickMs = now
        val amp = (STICK_MIN_AMP + intensity * (STICK_MAX_AMP - STICK_MIN_AMP))
            .toInt().coerceIn(1, 255)
        vibrate(STICK_MS, amp)
    }

    private fun vibrate(ms: Long, amplitude: Int) {
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, amplitude))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Exception) {
            // 部分设备在无振动马达或省电限制下会抛异常，静默忽略
        }
    }

    companion object {
        private const val KEY_MS = 18L
        private const val KEY_AMPLITUDE = 140
        private const val STICK_MS = 12L
        private const val STICK_INTERVAL_MS = 55L
        private const val STICK_MIN_INTENSITY = 0.06f
        private const val STICK_MIN_AMP = 40
        private const val STICK_MAX_AMP = 170
    }
}

/** 供子控件获取震动控制器；未注入时为 null，震动自动跳过。 */
val LocalHaptic = compositionLocalOf<HapticController?> { null }
