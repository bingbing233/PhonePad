package com.abeing.phonepad.hid

import kotlin.math.roundToInt

/**
 * 手柄当前状态。UI 每次交互产生一个新的不可变实例，
 * 由 [com.abeing.phonepad.hid.BluetoothHidController] 以固定频率读取并打包发送。
 *
 * 按键编号遵循 Xbox 布局的 HID Button 顺序：
 *  1=A  2=B  3=X  4=Y  5=LB  6=RB  7=LT(数字)  8=RT(数字)
 *  9=View/Back  10=Menu/Start  11=L3  12=R3  13=Guide/Home
 */
data class GamepadState(
    val leftStickX: Float = 0f,    // -1..1，右为正
    val leftStickY: Float = 0f,    // -1..1，上为正（发送时取反）
    val rightStickX: Float = 0f,
    val rightStickY: Float = 0f,
    val leftTrigger: Float = 0f,   // 0..1
    val rightTrigger: Float = 0f,  // 0..1
    val buttons: Set<GamepadButton> = emptySet(),
    val dpad: Dpad = Dpad.NEUTRAL,
    val home: Boolean = false,
    val back: Boolean = false,
) {
    /** 打包为 10 字节 HID 报告（不含 Report ID） */
    fun toReport(): ByteArray {
        val report = ByteArray(HidReportDescriptor.REPORT_SIZE)

        // 轴：-1..1 -> -127..127；Y 轴在屏幕上向上为正，HID 中向上为负，故取反
        report[0] = axisToByte(leftStickX)
        report[1] = axisToByte(-leftStickY)
        report[2] = axisToByte(rightStickX)
        report[3] = axisToByte(-rightStickY)

        // 扳机：0..1 -> 0..255
        report[4] = triggerToByte(leftTrigger)
        report[5] = triggerToByte(rightTrigger)

        // 按键位图：低字节 Button1..8，高字节 Button9..16
        var low = 0
        var high = 0
        for (button in buttons) {
            val bit = button.bitIndex
            if (bit < 8) low = low or (1 shl bit) else high = high or (1 shl (bit - 8))
        }
        report[6] = low.toByte()
        report[7] = high.toByte()

        // Hat switch：低 4 位为方向值，中立=8（Null state）
        report[8] = dpad.hatValue.toByte()

        // Consumer：bit0=Home, bit1=Back
        var consumer = 0
        if (home) consumer = consumer or 0x01
        if (back) consumer = consumer or 0x02
        report[9] = consumer.toByte()

        return report
    }

    private fun axisToByte(value: Float): Byte =
        (value.coerceIn(-1f, 1f) * 127f).roundToInt().toByte()

    private fun triggerToByte(value: Float): Byte =
        (value.coerceIn(0f, 1f) * 255f).roundToInt().toByte()
}

/** HID Button 编号对应的按键。bitIndex 从 0 开始，对应 HID Button N+1。 */
enum class GamepadButton(val label: String, val bitIndex: Int) {
    A("A", 0),
    B("B", 1),
    X("X", 2),
    Y("Y", 3),
    LB("LB", 4),
    RB("RB", 5),
    LT("LT", 6),
    RT("RT", 7),
    VIEW("VIEW", 8),
    MENU("MENU", 9),
    L3("L3", 10),
    R3("R3", 11),
    HOME("HOME", 12),
}

/** D-pad 方向，hatValue 为 HID Hat switch 的 0..7 方向值，8 表示中立。 */
enum class Dpad(val hatValue: Int) {
    NEUTRAL(8),
    N(0),
    NE(1),
    E(2),
    SE(3),
    S(4),
    SW(5),
    W(6),
    NW(7),
}
