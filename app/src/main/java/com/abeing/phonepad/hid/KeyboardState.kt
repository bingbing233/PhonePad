package com.abeing.phonepad.hid

/**
 * 键盘模式的一帧键盘状态：修饰键位图 + 最多 6 个同时按下的键码。
 */
data class KeyboardState(
    val modifiers: Int = 0,
    val keys: List<Int> = emptyList(),
) {
    /** 打包为 8 字节 HID 键盘报告（不含 Report ID）。 */
    fun toReport(): ByteArray {
        val report = ByteArray(HidKeyboardDescriptor.REPORT_SIZE)
        report[0] = modifiers.toByte()
        // report[1] 为保留字节，保持 0
        for (i in 0 until 6) {
            report[2 + i] = (keys.getOrNull(i) ?: KeyboardCodes.NONE).toByte()
        }
        return report
    }
}
