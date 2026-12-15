package com.abeing.phonepad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.KeyboardCodes
import com.abeing.phonepad.hid.KeyboardModifiers
import com.abeing.phonepad.hid.KeyboardState
import com.abeing.phonepad.ui.theme.PadColors
import com.abeing.phonepad.ui.theme.PadFont
import com.abeing.phonepad.ui.theme.PadShapes
import com.abeing.phonepad.ui.theme.PadSpace

/**
 * 键盘：屏幕 QWERTY 直发 HID 键码，不依赖手机输入法。
 * F1~F12 与 Home/End/PgUp/PgDn 顶行常驻，修饰键为点击锁定态，Shift 锁定影响字母与上档符号。
 */
@Composable
fun KeyboardScreen(
    controller: BluetoothHidController,
    onBackToHome: () -> Unit,
    onNavigate: (PadMode) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = remember { HapticController(context) }
    val startHid = rememberHidStartAction(controller)

    var heldMods by remember { mutableIntStateOf(0) }
    val shiftOn = (heldMods and KeyboardModifiers.LSHIFT) != 0

    fun tapKey(code: Int, needShift: Boolean = false) {
        haptic.keyPress()
        val mods = heldMods or if (needShift) KeyboardModifiers.LSHIFT else 0
        controller.sendKeyboardEvent(
            KeyboardState(mods, listOf(code)),
            KeyboardState(heldMods)
        )
        haptic.keyRelease()
    }
    fun toggleMod(mod: Int) {
        haptic.keyPress()
        heldMods = heldMods xor mod
        controller.sendKeyboardModifiers(heldMods)
        haptic.keyRelease()
    }
    fun ctrlAltDel() {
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

    PhonePadScaffold(
        current = PadMode.KEYBOARD,
        controller = controller,
        haptic = haptic,
        onHome = onBackToHome,
        onNavigate = onNavigate,
        onRequestStart = { startHid(null) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = PadSpace.TopBar + PadSpace.S3,
                    start = PadSpace.S3,
                    end = PadSpace.S3,
                    bottom = PadSpace.S3
                ),
            verticalArrangement = Arrangement.spacedBy(PadSpace.S1)
        ) {
            // F1~F12 + 导航键
            KeyRow {
                for (i in 1..12) {
                    KeyCap("F$i", Modifier.weight(1f).fillMaxHeight()) {
                        tapKey(KeyboardCodes.F1 + (i - 1))
                    }
                }
                listOf("Home" to KeyboardCodes.HOME, "End" to KeyboardCodes.END,
                    "PgUp" to KeyboardCodes.PAGE_UP, "PgDn" to KeyboardCodes.PAGE_DOWN)
                    .forEach { (label, code) ->
                        KeyCap(label, Modifier.weight(1f).fillMaxHeight()) { tapKey(code) }
                    }
            }
            // 修饰键锁定 + 编辑键
            KeyRow {
                listOf(
                    "Ctrl" to KeyboardModifiers.LCTRL, "Alt" to KeyboardModifiers.LALT,
                    "Shift" to KeyboardModifiers.LSHIFT, "Win" to KeyboardModifiers.LGUI
                ).forEach { (label, mod) ->
                    KeyCap(label, Modifier.weight(1f).fillMaxHeight(),
                        locked = (heldMods and mod) != 0) { toggleMod(mod) }
                }
                listOf("Esc" to KeyboardCodes.ESC, "Tab" to KeyboardCodes.TAB,
                    "Caps" to KeyboardCodes.CAPS_LOCK, "Del" to KeyboardCodes.DELETE)
                    .forEach { (label, code) ->
                        KeyCap(label, Modifier.weight(1f).fillMaxHeight()) { tapKey(code) }
                    }
            }
            // 数字行
            KeyRow {
                KeyCap("`", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.GRAVE, shiftOn) }
                for (i in 0..9) {
                    KeyCap((if (i == 9) 0 else i + 1).toString(), Modifier.weight(1f).fillMaxHeight()) {
                        tapKey(KeyboardCodes.NUM_1 + i, shiftOn)
                    }
                }
                KeyCap("-", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.MINUS, shiftOn) }
                KeyCap("=", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.EQUAL, shiftOn) }
                KeyCap("⌫", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.BACKSPACE) }
            }
            // Q 行
            KeyRow {
                ('Q'..'P').forEach { c ->
                    KeyCap(c.toString(), Modifier.weight(1f).fillMaxHeight()) {
                        tapKey(KeyboardCodes.A + (c - 'A'), shiftOn)
                    }
                }
                KeyCap("[", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.LBRACKET, shiftOn) }
                KeyCap("]", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.RBRACKET, shiftOn) }
                KeyCap("\\", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.BACKSLASH, shiftOn) }
            }
            // A 行
            KeyRow {
                ('A'..'L').forEach { c ->
                    KeyCap(c.toString(), Modifier.weight(1f).fillMaxHeight()) {
                        tapKey(KeyboardCodes.A + (c - 'A'), shiftOn)
                    }
                }
                KeyCap(";", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.SEMICOLON, shiftOn) }
                KeyCap("'", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.APOSTROPHE, shiftOn) }
                KeyCap("Enter", Modifier.weight(1.6f).fillMaxHeight()) { tapKey(KeyboardCodes.ENTER) }
            }
            // Z 行
            KeyRow {
                ('Z'..'M').forEach { c ->
                    KeyCap(c.toString(), Modifier.weight(1f).fillMaxHeight()) {
                        tapKey(KeyboardCodes.A + (c - 'A'), shiftOn)
                    }
                }
                KeyCap(",", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.COMMA, shiftOn) }
                KeyCap(".", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.PERIOD, shiftOn) }
                KeyCap("/", Modifier.weight(1f).fillMaxHeight()) { tapKey(KeyboardCodes.SLASH, shiftOn) }
            }
            // 底行：方向键 / Space / Ctrl+Alt+Del
            KeyRow {
                listOf("←" to KeyboardCodes.ARROW_LEFT, "↑" to KeyboardCodes.ARROW_UP,
                    "↓" to KeyboardCodes.ARROW_DOWN, "→" to KeyboardCodes.ARROW_RIGHT)
                    .forEach { (label, code) ->
                        KeyCap(label, Modifier.weight(1f).fillMaxHeight()) { tapKey(code) }
                    }
                KeyCap("Space", Modifier.weight(4f).fillMaxHeight()) { tapKey(KeyboardCodes.SPACE) }
                KeyCap("Ctrl+Alt+Del", Modifier.weight(2f).fillMaxHeight(), danger = true) { ctrlAltDel() }
            }
            Text(
                text = "直发 HID 键码，不依赖手机输入法 · Shift 锁定后字母大写、数字/标点变上档符号",
                color = PadColors.TextSecondary,
                fontSize = PadFont.Micro
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.KeyRow(
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(PadSpace.S1),
        content = content
    )
}

/** 键帽：实色可点控件；锁定时用品牌渐变 + 深字（Shift 锁定态）。 */
@Composable
private fun KeyCap(
    label: String,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    danger: Boolean = false,
    fontSize: TextUnit = PadFont.Micro,
    onTap: () -> Unit,
) {
    BlindKey(
        label = label,
        modifier = modifier,
        shape = PadShapes.Control,
        selected = locked,
        labelColor = if (danger) PadColors.Danger else PadColors.TextPrimary,
        fontSize = fontSize,
        fontWeight = if (locked) FontWeight.Bold else FontWeight.Normal,
        onTap = onTap
    )
}
