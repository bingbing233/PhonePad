package com.abeing.phonepad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.KeyboardCodes
import com.abeing.phonepad.hid.KeyboardState
import com.abeing.phonepad.ui.theme.PadColors
import com.abeing.phonepad.ui.theme.PadFont
import com.abeing.phonepad.ui.theme.PadShapes
import com.abeing.phonepad.ui.theme.PadSpace

/**
 * PPT 遥控：复用键盘 HID 形态（同一描述符，无需重新配对）。
 * 超大翻页键占满拇指落点，放映控制独立成行，方向键与 Space 前进保留。
 */
@Composable
fun PresenterScreen(
    controller: BluetoothHidController,
    onBackToKeyboard: () -> Unit,
    onNavigate: (PadMode) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = remember { HapticController(context) }
    val startHid = rememberHidStartAction(controller)

    fun press(code: Int) {
        haptic.keyPress()
        controller.sendKeyboardEvent(
            KeyboardState(0, listOf(code)),
            KeyboardState(0)
        )
        haptic.keyRelease()
    }

    PhonePadScaffold(
        current = PadMode.PRESENTER,
        controller = controller,
        haptic = haptic,
        onHome = onBackToKeyboard,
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
            verticalArrangement = Arrangement.spacedBy(PadSpace.S2)
        ) {
            // 超大翻页区 + 中央玻璃状态层
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
            ) {
                BlindKey(
                    label = "上一页",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = PadShapes.Card,
                    fontSize = PadFont.H1,
                    fontWeight = FontWeight.Bold,
                    onTap = { press(KeyboardCodes.PAGE_UP) }
                )
                GlassPanel(
                    modifier = Modifier.weight(0.7f).fillMaxHeight(),
                    shape = PadShapes.Card
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(PadSpace.S4),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "放映中",
                            color = PadColors.TextSecondary,
                            fontSize = PadFont.Micro
                        )
                        Text(
                            text = "PPT 遥控",
                            color = PadColors.TextPrimary,
                            fontSize = PadFont.Display,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "当前形态：PPT 遥控",
                            color = PadColors.TextSecondary,
                            fontSize = PadFont.Micro
                        )
                    }
                }
                BlindKey(
                    label = "下一页",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = PadShapes.Card,
                    fontSize = PadFont.H1,
                    fontWeight = FontWeight.Bold,
                    onTap = { press(KeyboardCodes.PAGE_DOWN) }
                )
            }

            // 放映控制
            Row(horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)) {
                BlindKey(
                    label = "退出放映",
                    modifier = Modifier.weight(1f).heightIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Caption,
                    onTap = { press(KeyboardCodes.ESC) }
                )
                BlindKey(
                    label = "播放",
                    modifier = Modifier.weight(1f).heightIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Caption,
                    selected = true,
                    onTap = { press(KeyboardCodes.F1 + 4) }
                )
                BlindKey(
                    label = "黑屏",
                    modifier = Modifier.weight(1f).heightIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Caption,
                    onTap = { press(KeyboardCodes.A + ('B' - 'A')) }
                )
                BlindKey(
                    label = "白屏",
                    modifier = Modifier.weight(1f).heightIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Caption,
                    onTap = { press(KeyboardCodes.A + ('W' - 'A')) }
                )
            }

            // 方向键与前进辅助（保留原有功能）
            Row(horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)) {
                listOf(
                    "←" to KeyboardCodes.ARROW_LEFT, "↑" to KeyboardCodes.ARROW_UP,
                    "↓" to KeyboardCodes.ARROW_DOWN, "→" to KeyboardCodes.ARROW_RIGHT
                ).forEach { (label, code) ->
                    BlindKey(
                        label = label,
                        modifier = Modifier.weight(1f).heightIn(min = PadSpace.TouchMin),
                        fontSize = PadFont.Body,
                        onTap = { press(code) }
                    )
                }
                BlindKey(
                    label = "Space 前进",
                    modifier = Modifier.weight(2f).heightIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Caption,
                    onTap = { press(KeyboardCodes.SPACE) }
                )
            }

            Text(
                text = "翻页键为超大实色盲操控件，目光无需离开电脑屏幕",
                color = PadColors.TextSecondary,
                fontSize = PadFont.Micro
            )
        }
    }
}
