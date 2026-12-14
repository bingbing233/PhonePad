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
 */
object HidReportDescriptor {

    const val REPORT_ID: Byte = 1
    const val REPORT_SIZE: Int = 10

    val DESCRIPTOR: ByteArray = byteArrayOf(
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x05,             // Usage (Game Pad)
        0xA1, 0x01,             // Collection (Application)
        0x85, 0x01,             //   Report ID (1)

        // ---- 4 个 8 位有符号轴: X / Y / Z / Rz ----
        0x09, 0x30,             //   Usage (X)  左摇杆 X
        0x09, 0x31,             //   Usage (Y)  左摇杆 Y
        0x09, 0x32,             //   Usage (Z)  右摇杆 X
        0x09, 0x35,             //   Usage (Rz) 右摇杆 Y
        0x15, 0x81,             //   Logical Minimum (-127)
        0x25, 0x7F,             //   Logical Maximum (127)
        0x75, 0x08,             //   Report Size (8)
        0x95, 0x04,             //   Report Count (4)
        0x81, 0x02,             //   Input (Data,Var,Abs)

        // ---- 2 个 8 位模拟扳机: Acceleration / Brake ----
        0x05, 0x02,             //   Usage Page (Simulation Control)
        0x15, 0x00,             //   Logical Minimum (0)
        0x26, 0xFF, 0x00,       //   Logical Maximum (255)
        0x09, 0xC4,             //   Usage (Acceleration) 左扳机
        0x09, 0xC5,             //   Usage (Brake) 右扳机
        0x75, 0x08,             //   Report Size (8)
        0x95, 0x02,             //   Report Count (2)
        0x81, 0x02,             //   Input (Data,Var,Abs)

        // ---- 16 个按键 ----
        0x05, 0x09,             //   Usage Page (Button)
        0x19, 0x01,             //   Usage Minimum (Button 1)
        0x29, 0x10,             //   Usage Maximum (Button 16)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x01,             //   Logical Maximum (1)
        0x75, 0x01,             //   Report Size (1)
        0x95, 0x10,             //   Report Count (16)
        0x81, 0x02,             //   Input (Data,Var,Abs)

        // ---- Hat switch (D-pad) ----
        0x05, 0x01,             //   Usage Page (Generic Desktop)
        0x09, 0x39,             //   Usage (Hat switch)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x07,             //   Logical Maximum (7)
        0x35, 0x00,             //   Physical Minimum (0)
        0x46, 0x3B, 0x01,       //   Physical Maximum (315)
        0x65, 0x14,             //   Unit (Eng Rotation: degrees)
        0x75, 0x04,             //   Report Size (4)
        0x95, 0x01,             //   Report Count (1)
        0x81, 0x42,             //   Input (Data,Var,Abs,Null)
        0x65, 0x00,             //   Unit (None)
        0x75, 0x04,             //   Report Size (4)
        0x95, 0x01,             //   Report Count (1)
        0x81, 0x03,             //   Input (Cnst,Var,Abs) 高 4 位保留

        // ---- Consumer 按键: Home / Back ----
        0x05, 0x0C,             //   Usage Page (Consumer)
        0x0A, 0x23, 0x02,       //   Usage (AC Home)
        0x0A, 0x24, 0x02,       //   Usage (AC Back)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x01,             //   Logical Maximum (1)
        0x75, 0x01,             //   Report Size (1)
        0x95, 0x02,             //   Report Count (2)
        0x81, 0x02,             //   Input (Data,Var,Abs)
        0x75, 0x06,             //   Report Size (6)
        0x95, 0x01,             //   Report Count (1)
        0x81, 0x03,             //   Input (Cnst,Var,Abs) 高 6 位保留

        0xC0                    // End Collection
    )
}
