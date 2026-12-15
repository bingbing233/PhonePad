package com.abeing.phonepad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidMode
import com.abeing.phonepad.hid.HidStatus
import com.abeing.phonepad.hid.KeyboardCodes
import com.abeing.phonepad.hid.KeyboardModifiers
import com.abeing.phonepad.hid.KeyboardState

/**
 * 键盘模式页面：屏幕 QWERTY 键盘，不依赖手机输入法。
 *  - 左侧：数字行 + QWERTY 三行 + Ctrl+Alt+Del / ⌫ / Enter / Space
 *  - 右侧：修饰键（Ctrl/Alt/Shift/Win 点击锁定）、编辑键、F1-F12、导航键、方向键
 *  - Shift 锁定后字母大写、数字/标点变上档符号
 */
@Composable
fun KeyboardScreen(
    controller: BluetoothHidController,
    onBackToHome: () -> Unit,
    onSwitchMode: (HidMode) -> Unit = {},
) {
    val context = LocalContext.current
    val hidStatus by controller.status.collectAsState(initial = HidStatus.Idle)
    val haptic = remember { HapticController(context) }

    // 当前保持按下的修饰键位图（Ctrl/Alt/Shift/Win 为点击锁定式）
    var heldMods by remember { mutableIntStateOf(0) }
    val shiftOn = (heldMods and KeyboardModifiers.LSHIFT) != 0

    fun tapKey(code: Int, needShift: Boolean = false) {
        haptic.keyPress()
        val mods = heldMods or if (needShift) KeyboardModifiers.LSHIFT else 0
        controller.sendKeyboardEvent(
            KeyboardState(mods, listOf(code)),
            KeyboardState(heldMods) // 抬起：清键码，保留仍锁定的修饰键
        )
        haptic.keyRelease()
    }

    fun toggleMod(mod: Int) {
        haptic.keyPress()
        heldMods = heldMods xor mod
        controller.sendKeyboardModifiers(heldMods)
        haptic.keyRelease()
    }

    val statusText = when (val s = hidStatus) {
        is HidStatus.Connected -> "已连接：${s.deviceName}"
        HidStatus.Registered -> "已注册 · 等待电脑连接"
        HidStatus.Registering -> "注册中…"
        HidStatus.BluetoothOff -> "蓝牙未开启"
        HidStatus.PermissionDenied -> "缺少蓝牙权限"
        HidStatus.Unsupported -> "设备不支持"
        HidStatus.Error -> "注册失败"
        HidStatus.Idle -> "未启动"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF111517), Color(0xFF0B0D0F)))
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // ---- 顶栏：返回 / 切换条 / 状态 / 震动 ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            KeyButton(label = "← 主页", onClick = onBackToHome, height = 32.dp, fontSize = 12.sp)
            Spacer(modifier = Modifier.width(10.dp))
            ModeSwitcher(current = HidMode.KEYBOARD, onSelect = onSwitchMode)
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = statusText, color = Color(0xFF9AA29D), fontSize = 12.sp)
            Spacer(modifier = Modifier.weight(1f))
            HapticToggle(enabled = haptic.enabled, onToggle = { haptic.toggle() })
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ================= 左侧：QWERTY 主键区 =================
            Column(
                modifier = Modifier.weight(1.15f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 数字行：1..0 - =
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val nums = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
                    nums.forEachIndexed { i, label ->
                        KeyButton(label, modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                            tapKey(KeyboardCodes.NUM_1 + i, shiftOn)
                        }
                    }
                    KeyButton("-", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.MINUS, shiftOn)
                    }
                    KeyButton("=", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.EQUAL, shiftOn)
                    }
                }
                // Q 行：Q..P [ ]
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ('Q'..'P').forEach { c ->
                        KeyButton(c.toString(), modifier = Modifier.weight(1f), height = 34.dp, fontSize = 13.sp) {
                            tapKey(KeyboardCodes.A + (c - 'A'), shiftOn)
                        }
                    }
                    KeyButton("[", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.LBRACKET, shiftOn)
                    }
                    KeyButton("]", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.RBRACKET, shiftOn)
                    }
                }
                // A 行：A..L ; '
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ('A'..'L').forEach { c ->
                        KeyButton(c.toString(), modifier = Modifier.weight(1f), height = 34.dp, fontSize = 13.sp) {
                            tapKey(KeyboardCodes.A + (c - 'A'), shiftOn)
                        }
                    }
                    KeyButton(";", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.SEMICOLON, shiftOn)
                    }
                    KeyButton("'", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.APOSTROPHE, shiftOn)
                    }
                }
                // Z 行：Z..M , . /
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ('Z'..'M').forEach { c ->
                        KeyButton(c.toString(), modifier = Modifier.weight(1f), height = 34.dp, fontSize = 13.sp) {
                            tapKey(KeyboardCodes.A + (c - 'A'), shiftOn)
                        }
                    }
                    KeyButton(",", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.COMMA, shiftOn)
                    }
                    KeyButton(".", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.PERIOD, shiftOn)
                    }
                    KeyButton("/", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.SLASH, shiftOn)
                    }
                }
                // 底行：Ctrl+Alt+Del / ⌫ / Enter / Space
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KeyButton(
                        "Ctrl+Alt+Del",
                        modifier = Modifier.weight(1.5f),
                        height = 34.dp,
                        fontSize = 11.sp,
                        danger = true
                    ) {
                        haptic.keyPress()
                        controller.sendKeyboardEvent(
                            KeyboardState(
                                KeyboardModifiers.LCTRL or KeyboardModifiers.LALT,
                                listOf(KeyboardCodes.DELETE)
                            ),
                            KeyboardState(heldMods)
                        )
                        haptic.keyRelease()
                    }
                    KeyButton("⌫", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 13.sp) {
                        tapKey(KeyboardCodes.BACKSPACE)
                    }
                    KeyButton("Enter", modifier = Modifier.weight(1.2f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.ENTER)
                    }
                    KeyButton("Space", modifier = Modifier.weight(2.2f), height = 34.dp, fontSize = 12.sp) {
                        tapKey(KeyboardCodes.SPACE)
                    }
                }
            }

            // ================= 右侧：修饰键 + 功能键 =================
            Column(
                modifier = Modifier.weight(0.85f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 修饰键：点击锁定
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToggleKey("Ctrl", KeyboardModifiers.LCTRL, heldMods, Modifier.weight(1f)) { toggleMod(KeyboardModifiers.LCTRL) }
                    ToggleKey("Alt", KeyboardModifiers.LALT, heldMods, Modifier.weight(1f)) { toggleMod(KeyboardModifiers.LALT) }
                    ToggleKey("Shift", KeyboardModifiers.LSHIFT, heldMods, Modifier.weight(1f)) { toggleMod(KeyboardModifiers.LSHIFT) }
                    ToggleKey("Win", KeyboardModifiers.LGUI, heldMods, Modifier.weight(1f)) { toggleMod(KeyboardModifiers.LGUI) }
                }
                // 编辑键
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KeyButton("Esc", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.ESC) }
                    KeyButton("Tab", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.TAB) }
                    KeyButton("Caps", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.CAPS_LOCK) }
                    KeyButton("Del", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.DELETE) }
                }
                // F1-F6 / F7-F12
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 1..6) {
                        KeyButton("F$i", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 11.sp) {
                            tapKey(KeyboardCodes.F1 + (i - 1))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 7..12) {
                        KeyButton("F$i", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 11.sp) {
                            tapKey(KeyboardCodes.F1 + (i - 1))
                        }
                    }
                }
                // 导航键
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KeyButton("Home", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 11.sp) { tapKey(KeyboardCodes.HOME) }
                    KeyButton("End", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 11.sp) { tapKey(KeyboardCodes.END) }
                    KeyButton("PgUp", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 11.sp) { tapKey(KeyboardCodes.PAGE_UP) }
                    KeyButton("PgDn", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 11.sp) { tapKey(KeyboardCodes.PAGE_DOWN) }
                }
                // 方向键
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KeyButton("←", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.ARROW_LEFT) }
                    KeyButton("↑", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.ARROW_UP) }
                    KeyButton("↓", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.ARROW_DOWN) }
                    KeyButton("→", modifier = Modifier.weight(1f), height = 34.dp, fontSize = 12.sp) { tapKey(KeyboardCodes.ARROW_RIGHT) }
                }
            }
        }

        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "屏幕键盘直发 HID 键码，不依赖手机输入法 · Shift 锁定后字母大写、数字/标点变上档符号",
            color = Color(0xFF5E666B),
            fontSize = 10.sp
        )
    }
}

/** 普通按键：深灰立体小按钮。 */
@Composable
private fun KeyButton(
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    fontSize: TextUnit = 13.sp,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val borderColor =
        if (danger) Color(0xFFE5484D).copy(alpha = 0.55f) else XboxGreenLite.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .height(height)
            .background(Brush.verticalGradient(listOf(Color(0xFF282E33), Color(0xFF191D20))), RoundedCornerShape(9.dp))
            .border(1.dp, borderColor, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 修饰键锁定按钮：锁定时高亮 Xbox 绿。 */
@Composable
private fun ToggleKey(
    label: String,
    mod: Int,
    heldMods: Int,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    val held = (heldMods and mod) != 0
    Box(
        modifier = modifier
            .height(34.dp)
            .background(
                if (held) Brush.verticalGradient(listOf(XboxGreen, Color(0xFF0C5E0C)))
                else Brush.verticalGradient(listOf(Color(0xFF282E33), Color(0xFF191D20))),
                RoundedCornerShape(9.dp)
            )
            .border(
                1.dp,
                if (held) XboxGreenLite else XboxGreenLite.copy(alpha = 0.35f),
                RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (held) Color.White else Color(0xFFB9C0C4),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
