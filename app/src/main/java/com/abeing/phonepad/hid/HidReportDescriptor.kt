package com.abeing.phonepad.hid

/**
 * 标准游戏手柄 HID Report Descriptor。
 *
 * 报告布局（Report ID = 1，共 10 字节 payload）：
 *   byte 0 : 左摇杆 X   (-127..127, 中位 0)
 *   byte 1 : 左摇杆 Y   (-127..127, 中位 0，向上为负)
 *   byte 2 : 右摇杆 X   (Z)
 *   byte 3 : 右摇杆 Y   (Rz)
 *   byte 4 : 左扳机 LT  (0..255, Simulation Acceleration)
 *   byte 5 : 右扳机 RT  (0..255, Simulation Brake)
 *   byte 6 : 按键位图低字节 (Button 1..8)
 *   byte 7 : 按键位图高字节 (Button 9..16)
 *   byte 8 : Hat switch (D-pad) 低 4 位 + 保留高 4 位
 *   byte 9 : Consumer (Home/Back) 低 2 位 + 保留高 6 位
 *
 * 该描述符参考 Android CDD 与常见 HID Gamepad 实现，Windows/Linux 可免驱识别为
 * HID-compliant game controller。
 *
 * 注意：Kotlin 整数字面量默认是 Int，放进 ByteArray 必须逐个 .toByte()。
 */
object HidReportDescriptor {

    const val REPORT_ID: Int = 1
    const val REPORT_SIZE: Int = 10

    val DESCRIPTOR: ByteArray = byteArrayOf(
        0x05.toByte(), 0x01.toByte(),               // Usage Page (Generic Desktop)
        0x09.toByte(), 0x05.toByte(),               // Usage (Game Pad)
        0xA1.toByte(), 0x01.toByte(),               // Collection (Application)
        0x85.toByte(), 0x01.toByte(),               //   Report ID (1)

        // ---- 4 个 8 位有符号轴: X / Y / Z / Rz ----
        0x09.toByte(), 0x30.toByte(),               //   Usage (X)  左摇杆 X
        0x09.toByte(), 0x31.toByte(),               //   Usage (Y)  左摇杆 Y
        0x09.toByte(), 0x32.toByte(),               //   Usage (Z)  右摇杆 X
        0x09.toByte(), 0x35.toByte(),               //   Usage (Rz) 右摇杆 Y
        0x15.toByte(), 0x81.toByte(),               //   Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),               //   Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),               //   Report Size (8)
        0x95.toByte(), 0x04.toByte(),               //   Report Count (4)
        0x81.toByte(), 0x02.toByte(),               //   Input (Data,Var,Abs)

        // ---- 2 个 8 位模拟扳机: Acceleration / Brake ----
        0x05.toByte(), 0x02.toByte(),               //   Usage Page (Simulation Control)
        0x15.toByte(), 0x00.toByte(),               //   Logical Minimum (0)
        0x26.toByte(), 0xFF.toByte(), 0x00.toByte(),//   Logical Maximum (255)
        0x09.toByte(), 0xC4.toByte(),               //   Usage (Acceleration) 左扳机
        0x09.toByte(), 0xC5.toByte(),               //   Usage (Brake) 右扳机
        0x75.toByte(), 0x08.toByte(),               //   Report Size (8)
        0x95.toByte(), 0x02.toByte(),               //   Report Count (2)
        0x81.toByte(), 0x02.toByte(),               //   Input (Data,Var,Abs)

        // ---- 16 个按键 ----
        0x05.toByte(), 0x09.toByte(),               //   Usage Page (Button)
        0x19.toByte(), 0x01.toByte(),               //   Usage Minimum (Button 1)
        0x29.toByte(), 0x10.toByte(),               //   Usage Maximum (Button 16)
        0x15.toByte(), 0x00.toByte(),               //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),               //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),               //   Report Size (1)
        0x95.toByte(), 0x10.toByte(),               //   Report Count (16)
        0x81.toByte(), 0x02.toByte(),               //   Input (Data,Var,Abs)

        // ---- Hat switch (D-pad) ----
        0x05.toByte(), 0x01.toByte(),               //   Usage Page (Generic Desktop)
        0x09.toByte(), 0x39.toByte(),               //   Usage (Hat switch)
        0x15.toByte(), 0x00.toByte(),               //   Logical Minimum (0)
        0x25.toByte(), 0x07.toByte(),               //   Logical Maximum (7)
        0x35.toByte(), 0x00.toByte(),               //   Physical Minimum (0)
        0x46.toByte(), 0x3B.toByte(), 0x01.toByte(),//   Physical Maximum (315)
        0x65.toByte(), 0x14.toByte(),               //   Unit (Eng Rotation: degrees)
        0x75.toByte(), 0x04.toByte(),               //   Report Size (4)
        0x95.toByte(), 0x01.toByte(),               //   Report Count (1)
        0x81.toByte(), 0x42.toByte(),               //   Input (Data,Var,Abs,Null)
        0x65.toByte(), 0x00.toByte(),               //   Unit (None)
        0x75.toByte(), 0x04.toByte(),               //   Report Size (4)
        0x95.toByte(), 0x01.toByte(),               //   Report Count (1)
        0x81.toByte(), 0x03.toByte(),               //   Input (Cnst,Var,Abs) 高 4 位保留

        // ---- Consumer 按键: Home / Back ----
        0x05.toByte(), 0x0C.toByte(),               //   Usage Page (Consumer)
        0x0A.toByte(), 0x23.toByte(), 0x02.toByte(),//   Usage (AC Home)
        0x0A.toByte(), 0x24.toByte(), 0x02.toByte(),//   Usage (AC Back)
        0x15.toByte(), 0x00.toByte(),               //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),               //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),               //   Report Size (1)
        0x95.toByte(), 0x02.toByte(),               //   Report Count (2)
        0x81.toByte(), 0x02.toByte(),               //   Input (Data,Var,Abs)
        0x75.toByte(), 0x06.toByte(),               //   Report Size (6)
        0x95.toByte(), 0x01.toByte(),               //   Report Count (1)
        0x81.toByte(), 0x03.toByte(),               //   Input (Cnst,Var,Abs) 高 6 位保留

        0xC0.toByte()                               // End Collection
    )
}
