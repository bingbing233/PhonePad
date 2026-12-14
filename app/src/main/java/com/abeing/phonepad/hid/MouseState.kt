package com.abeing.phonepad.hid

import kotlin.math.roundToInt

/**
 * 触控板模式的一帧鼠标状态。
 *
 * dx/dy 为相对位移（HID 单位，-127..127），wheel 为滚轮增量。
 * UI 侧通过控制器的 addMouseDelta / addMouseWheel 累积增量，
 * 控制器以 60Hz 取走并清零后打包发送，小数部分会保留到下一帧，保证慢速滑动不丢精度。
 */
data class MouseState(
    val left: Boolean = false,
    val right: Boolean = false,
    val dx: Int = 0,
    val dy: Int = 0,
    val wheel: Int = 0,
) {
    /** 打包为 4 字节 HID 鼠标报告（不含 Report ID）。 */
    fun toReport(): ByteArray {
        val report = ByteArray(HidMouseDescriptor.REPORT_SIZE)
        var buttons = 0
        if (left) buttons = buttons or 0x01
        if (right) buttons = buttons or 0x02
        report[0] = buttons.toByte()
        report[1] = dx.coerceIn(-127, 127).toByte()
        report[2] = dy.coerceIn(-127, 127).toByte()
        report[3] = wheel.coerceIn(-127, 127).toByte()
        return report
    }
}
