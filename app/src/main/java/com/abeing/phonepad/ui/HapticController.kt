package com.abeing.phonepad.ui

import android.content.Context
import android.os.Build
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
 *  - keyRelease()：按键抬起，一次更轻的短促震动
 *  - stickDirection()：摇杆方向变化时震动一次（固定方向保持不震），强度随偏离量变化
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

    // 摇杆上次所处方向扇区（8 扇区，每 45° 一个）；-1 表示不在有效偏移内
    private var lastStickSector = -1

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

    /** 按键抬起：比按下更轻的一次震动，给手指"松开了"的确认感 */
    fun keyRelease() {
        if (!enabled) return
        vibrate(KEY_MS, KEY_RELEASE_AMPLITUDE)
    }

    /**
     * 摇杆方向变化震动：只有当方向跨入新的 45° 扇区时震一次，
     * 固定方向拖住不动完全不震。intensity 为 0..1 的偏离量。
     */
    fun stickDirection(intensity: Float, angleDeg: Float) {
        if (!enabled || intensity <= STICK_MIN_INTENSITY) {
            lastStickSector = -1
            return
        }
        val normalized = (angleDeg + 360f) % 360f
        val sector = (normalized / 45f).toInt().coerceIn(0, 7)
        if (sector == lastStickSector) return
        lastStickSector = sector
        val amp = (STICK_MIN_AMP + intensity * (STICK_MAX_AMP - STICK_MIN_AMP))
            .toInt().coerceIn(1, 255)
        vibrate(STICK_MS, amp)
    }

    /** 摇杆松手回中：清空扇区记忆，下次拨动会重新震一下。 */
    fun stickReset() {
        lastStickSector = -1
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
        private const val KEY_RELEASE_AMPLITUDE = 90
        private const val STICK_MS = 12L
        // 低于该偏离量视为"没在拨动"，不参与方向判定，也避免中心抖动刷震动
        private const val STICK_MIN_INTENSITY = 0.12f
        private const val STICK_MIN_AMP = 40
        private const val STICK_MAX_AMP = 170
    }
}

/** 供子控件获取震动控制器；未注入时为 null，震动自动跳过。 */
val LocalHaptic = compositionLocalOf<HapticController?> { null }
