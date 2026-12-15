package com.abeing.phonepad.hid

/**
 * 触控板模式的 HID 描述符：标准三键鼠标 + 垂直滚轮。
 *
 * 相对位移 (X/Y) 与滚轮 (Wheel) 均为 8 位有符号数（-127..127），
 * 报告格式 4 字节：[按键位图][dx][dy][wheel]。
 * Android 的 BluetoothHidDevice 以 SUBCLASS1_MOUSE 注册后，
 * Windows / macOS 会将其识别为标准蓝牙鼠标。
 */
object HidMouseDescriptor {

    /** 鼠标报告 ID，与手柄描述符的 Report ID 相互独立。 */
    const val REPORT_ID = 2

    /** 鼠标报告长度：按键 1 字节 + X/Y 各 1 字节 + 滚轮 1 字节。 */
    const val REPORT_SIZE = 4

    private fun b(vararg bytes: Int): ByteArray = ByteArray(bytes.size) { bytes[it].toByte() }

    /**
     * 描述符字节流（与 Linux 内核文档的标准鼠标描述符完全一致，macOS 兼容性最好）：
     *  - Usage Page (Generic Desktop) / Usage (Mouse)
     *  - Button 1..3（1 位 ×3 + 5 位填充）
     *  - X/Y/Wheel 相对位移（8 位有符号 ×3，合并为单个 Input 项）
     *
     * 注意：不要把 Wheel 拆成单独的 Input 项，部分 macOS 版本解析非标准分组时
     * 会丢按键位。改过描述符后，主机端必须删除配对重新配对才会重新读取。
     */
    val DESCRIPTOR: ByteArray = b(
        0x05, 0x01,       // Usage Page (Generic Desktop)
        0x09, 0x02,       // Usage (Mouse)
        0xA1, 0x01,       // Collection (Application)
        0x85, 0x02,       //   Report ID (2)
        0x09, 0x01,       //   Usage (Pointer)
        0xA1, 0x00,       //   Collection (Physical)
        0x05, 0x09,       //     Usage Page (Button)
        0x19, 0x01,       //     Usage Minimum (Button 1)
        0x29, 0x03,       //     Usage Maximum (Button 3)
        0x15, 0x00,       //     Logical Minimum (0)
        0x25, 0x01,       //     Logical Maximum (1)
        0x75, 0x01,       //     Report Size (1)
        0x95, 0x03,       //     Report Count (3)
        0x81, 0x02,       //     Input (Data, Var, Abs)
        0x75, 0x05,       //     Report Size (5)
        0x95, 0x01,       //     Report Count (1)
        0x81, 0x01,       //     Input (Const, Arr, Abs) —— 位对齐填充
        0x05, 0x01,       //     Usage Page (Generic Desktop)
        0x09, 0x30,       //     Usage (X)
        0x09, 0x31,       //     Usage (Y)
        0x09, 0x38,       //     Usage (Wheel)
        0x15, 0x81,       //     Logical Minimum (-127)
        0x25, 0x7F,       //     Logical Maximum (127)
        0x75, 0x08,       //     Report Size (8)
        0x95, 0x03,       //     Report Count (3)
        0x81, 0x06,       //     Input (Data, Var, Rel)
        0xC0,             //   End Collection (Physical)
        0xC0              // End Collection (Application)
    )
}
