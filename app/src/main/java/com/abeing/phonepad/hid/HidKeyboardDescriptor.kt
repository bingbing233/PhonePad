package com.abeing.phonepad.hid

/**
 * 蓝牙 HID 键盘描述符（标准 104 键 Boot Keyboard 布局）。
 *
 * 报告格式（Report ID=3，共 8 字节，不含 Report ID）：
 *  - byte 0：修饰键位图（LeftCtrl..RightGUI，每位 1 bit）
 *  - byte 1：保留（常量 0）
 *  - byte 2..7：6 键无冲数组（HID 键码 0x00..0x65，0 表示无按键）
 * 另声明 LED Output 报告（NumLock/CapsLock 等），主机可下发指示灯状态。
 */
object HidKeyboardDescriptor {

    const val REPORT_ID = 3

    /** 输入报告长度：1 修饰键 + 1 保留 + 6 键码。 */
    const val REPORT_SIZE = 8

    private fun b(vararg bytes: Int): ByteArray = ByteArray(bytes.size) { bytes[it].toByte() }

    val DESCRIPTOR: ByteArray = b(
        0x05, 0x01,       // Usage Page (Generic Desktop)
        0x09, 0x06,       // Usage (Keyboard)
        0xA1, 0x01,       // Collection (Application)
        0x85, 0x03,       //   Report ID (3)
        0x05, 0x07,       //   Usage Page (Key Codes)
        0x19, 0xE0,       //   Usage Minimum (224, Left Control)
        0x29, 0xE7,       //   Usage Maximum (231, Right GUI)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x01,       //   Logical Maximum (1)
        0x75, 0x01,       //   Report Size (1)
        0x95, 0x08,       //   Report Count (8)
        0x81, 0x02,       //   Input (Data, Var, Abs) —— 修饰键位图
        0x95, 0x01,       //   Report Count (1)
        0x75, 0x08,       //   Report Size (8)
        0x81, 0x01,       //   Input (Const, Arr, Abs) —— 保留字节
        0x95, 0x06,       //   Report Count (6)
        0x75, 0x08,       //   Report Size (8)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x65,       //   Logical Maximum (101)
        0x19, 0x00,       //   Usage Minimum (0, 无事件)
        0x29, 0x65,       //   Usage Maximum (101)
        0x81, 0x00,       //   Input (Data, Arr, Abs) —— 6 键无冲数组
        0x85, 0x03,       //   Report ID (3) —— Output 报告同样需要显式 Report ID（HID 规范要求）
        0x05, 0x08,       //   Usage Page (LEDs)
        0x19, 0x01,       //   Usage Minimum (1, Num Lock)
        0x29, 0x05,       //   Usage Maximum (5, Kana)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x01,       //   Logical Maximum (1)
        0x75, 0x01,       //   Report Size (1)
        0x95, 0x05,       //   Report Count (5)
        0x91, 0x02,       //   Output (Data, Var, Abs) —— LED 状态
        0x95, 0x03,       //   Report Count (3)
        0x75, 0x01,       //   Report Size (1)
        0x91, 0x03,       //   Output (Const, Var, Abs) —— 填充
        0xC0              // End Collection (Application)
    )
}

/** HID 键盘修饰键位图（bit0..bit7）。 */
object KeyboardModifiers {
    const val LCTRL = 0x01
    const val LSHIFT = 0x02
    const val LALT = 0x04
    const val LGUI = 0x08      // Win / Cmd
    const val RCTRL = 0x10
    const val RSHIFT = 0x20
    const val RALT = 0x40
    const val RGUI = 0x80
}

/** HID 键盘键码（Usage Page: Key Codes）。 */
object KeyboardCodes {
    const val NONE = 0x00
    const val A = 0x04   // A..Z = 0x04..0x1D
    const val Z = 0x1D
    const val NUM_1 = 0x1E  // 1..9,0 = 0x1E..0x27
    const val NUM_0 = 0x27
    const val ENTER = 0x28
    const val ESC = 0x29
    const val BACKSPACE = 0x2A
    const val TAB = 0x2B
    const val SPACE = 0x2C
    const val MINUS = 0x2D
    const val EQUAL = 0x2E
    const val LBRACKET = 0x2F
    const val RBRACKET = 0x30
    const val BACKSLASH = 0x31
    const val SEMICOLON = 0x33
    const val APOSTROPHE = 0x34
    const val GRAVE = 0x35
    const val COMMA = 0x36
    const val PERIOD = 0x37
    const val SLASH = 0x38
    const val CAPS_LOCK = 0x39
    const val F1 = 0x3A  // F1..F12 = 0x3A..0x45
    const val F12 = 0x45
    const val DELETE = 0x4A
    const val HOME = 0x4A + 1  // 0x4B
    const val END = 0x4D
    const val PAGE_UP = 0x4E
    const val PAGE_DOWN = 0x4F
    const val ARROW_RIGHT = 0x4F + 1  // 0x50
    const val ARROW_LEFT = 0x50 + 1   // 0x51
    const val ARROW_DOWN = 0x51 + 1   // 0x52
    const val ARROW_UP = 0x52 + 1     // 0x53

    /** 字符 → (键码, 是否需要 Shift)，US QWERTY 布局。不支持则返回 null。 */
    fun mapChar(c: Char): Pair<Int, Boolean>? = when (c) {
        in 'a'..'z' -> Pair(A + (c - 'a'), false)
        in 'A'..'Z' -> Pair(A + (c - 'A'), true)
        in '1'..'9' -> Pair(NUM_1 + (c - '1'), false)
        '0' -> Pair(NUM_0, false)
        ' ' -> Pair(SPACE, false)
        '\n', '\r' -> Pair(ENTER, false)
        '\t' -> Pair(TAB, false)
        '!' -> Pair(NUM_1, true); '@' -> Pair(NUM_1 + 1, true)
        '#' -> Pair(NUM_1 + 2, true); '$' -> Pair(NUM_1 + 3, true)
        '%' -> Pair(NUM_1 + 4, true); '^' -> Pair(NUM_1 + 5, true)
        '&' -> Pair(NUM_1 + 6, true); '*' -> Pair(NUM_1 + 7, true)
        '(' -> Pair(NUM_1 + 8, true); ')' -> Pair(NUM_0, true)
        '-' -> Pair(MINUS, false); '_' -> Pair(MINUS, true)
        '=' -> Pair(EQUAL, false); '+' -> Pair(EQUAL, true)
        '[' -> Pair(LBRACKET, false); '{' -> Pair(LBRACKET, true)
        ']' -> Pair(RBRACKET, false); '}' -> Pair(RBRACKET, true)
        '\\' -> Pair(BACKSLASH, false); '|' -> Pair(BACKSLASH, true)
        ';' -> Pair(SEMICOLON, false); ':' -> Pair(SEMICOLON, true)
        '\'' -> Pair(APOSTROPHE, false); '"' -> Pair(APOSTROPHE, true)
        '`' -> Pair(GRAVE, false); '~' -> Pair(GRAVE, true)
        ',' -> Pair(COMMA, false); '<' -> Pair(COMMA, true)
        '.' -> Pair(PERIOD, false); '>' -> Pair(PERIOD, true)
        '/' -> Pair(SLASH, false); '?' -> Pair(SLASH, true)
        else -> null
    }
}
