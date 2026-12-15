package com.abeing.phonepad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.Dpad
import com.abeing.phonepad.hid.GamepadButton
import com.abeing.phonepad.hid.GamepadState
import com.abeing.phonepad.ui.theme.PadColors
import com.abeing.phonepad.ui.theme.PadFont
import com.abeing.phonepad.ui.theme.PadRadius
import com.abeing.phonepad.ui.theme.PadShapes
import com.abeing.phonepad.ui.theme.PadSpace

/**
 * 游戏手柄：保留 Xbox 非对称布局与拇指弧，控件全部实色，玻璃退到承载层。
 * 左右拇指弧各占 30%，中央 40% 作为状态与容错区。
 */
@Composable
fun GamepadScreen(
    controller: BluetoothHidController,
    onBackToHome: () -> Unit = {},
    onNavigate: (PadMode) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = remember { HapticController(context) }
    val startHid = rememberHidStartAction(controller)
    var state by remember { mutableStateOf(GamepadState()) }

    LaunchedEffect(state) { controller.updateState(state) }

    CompositionLocalProvider(LocalHaptic provides haptic) {
        PhonePadScaffold(
            current = PadMode.GAMEPAD,
            controller = controller,
            haptic = haptic,
            onHome = onBackToHome,
            onNavigate = onNavigate,
            onRequestStart = { startHid(null) }
        ) { isFullscreen ->
            // §8 全屏切换时控件间距由 20dp 拉到 72dp
            val groupGap = if (isFullscreen) 72.dp else 20.dp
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
                // 肩键 LT / LB / RB / RT + 系统键 V / X / M
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
                ) {
                    BlindKey(
                        label = "LT",
                        modifier = Modifier.size(width = PadSpace.TouchMin, height = 44.dp),
                        fontSize = PadFont.Caption,
                        onDown = {
                            state = state.setButton(GamepadButton.LT, it)
                                .copy(leftTrigger = if (it) 1f else 0f)
                        }
                    )
                    BlindKey(
                        label = "LB",
                        modifier = Modifier.size(width = PadSpace.TouchMin, height = 44.dp),
                        fontSize = PadFont.Caption,
                        onDown = { state = state.setButton(GamepadButton.LB, it) }
                    )
                    Box(modifier = Modifier.weight(1f))
                    BlindKey(
                        label = "RB",
                        modifier = Modifier.size(width = PadSpace.TouchMin, height = 44.dp),
                        fontSize = PadFont.Caption,
                        onDown = { state = state.setButton(GamepadButton.RB, it) }
                    )
                    BlindKey(
                        label = "RT",
                        modifier = Modifier.size(width = PadSpace.TouchMin, height = 44.dp),
                        fontSize = PadFont.Caption,
                        onDown = {
                            state = state.setButton(GamepadButton.RT, it)
                                .copy(rightTrigger = if (it) 1f else 0f)
                        }
                    )
                    Box(modifier = Modifier.weight(1f))
                    BlindKey(
                        label = "V",
                        modifier = Modifier.size(PadSpace.TouchMin),
                        shape = CircleShape,
                        fontSize = PadFont.Caption,
                        onDown = { state = state.setButton(GamepadButton.VIEW, it) }
                    )
                    BlindKey(
                        label = "X",
                        modifier = Modifier.size(PadSpace.TouchMin),
                        shape = CircleShape,
                        fill = PadColors.Brand,
                        labelColor = PadColors.OnBrand,
                        fontSize = PadFont.H2,
                        fontWeight = FontWeight.Bold,
                        onDown = { state = state.copy(home = it) }
                    )
                    BlindKey(
                        label = "M",
                        modifier = Modifier.size(PadSpace.TouchMin),
                        shape = CircleShape,
                        fontSize = PadFont.Caption,
                        onDown = { state = state.setButton(GamepadButton.MENU, it) }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    // 左拇指弧：摇杆 / 十字键
                    Column(
                        modifier = Modifier.weight(3f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        VirtualJoystick(
                            size = 136.dp,
                            onMove = { x, y -> state = state.copy(leftStickX = x, leftStickY = y) }
                        )
                        Spacer(modifier = Modifier.height(groupGap))
                        DpadControl(onDirection = { state = state.copy(dpad = it) })
                    }

                    // 中央容错区：玻璃说明层，不设可点控件
                    Column(
                        modifier = Modifier.weight(4f).padding(horizontal = PadSpace.S2),
                        verticalArrangement = Arrangement.Center
                    ) {
                        GlassPanel(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(PadSpace.S4),
                                verticalArrangement = Arrangement.spacedBy(PadSpace.S2)
                            ) {
                                Text(
                                    text = "当前形态",
                                    color = PadColors.TextSecondary,
                                    fontSize = PadFont.Micro
                                )
                                Text(
                                    text = "游戏手柄",
                                    color = PadColors.TextPrimary,
                                    fontSize = PadFont.H1,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "中央留作拇指容错区，不设可点控件",
                                    color = PadColors.TextSecondary,
                                    fontSize = PadFont.Micro
                                )
                                Text(
                                    text = "切换形态后，部分电脑需要删除配对重新连接。",
                                    color = PadColors.Warning,
                                    fontSize = PadFont.Micro
                                )
                            }
                        }
                    }

                    // 右拇指弧：ABXY / 右摇杆
                    Column(
                        modifier = Modifier.weight(3f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        FaceButtons(
                            pressed = state.buttons,
                            onPress = { btn, down -> state = state.setButton(btn, down) }
                        )
                        Spacer(modifier = Modifier.height(groupGap))
                        VirtualJoystick(
                            size = 136.dp,
                            onMove = { x, y -> state = state.copy(rightStickX = x, rightStickY = y) }
                        )
                    }
                }
            }
        }
    }
}

private fun GamepadState.setButton(button: GamepadButton, down: Boolean): GamepadState = copy(
    buttons = if (down) buttons + button else buttons - button
)

/** ABXY 菱形：四键沿用识别色但降饱和，均为实色，深字压在亮键面上。 */
@Composable
private fun FaceButtons(
    pressed: Set<GamepadButton>,
    onPress: (GamepadButton, Boolean) -> Unit,
) {
    Box(modifier = Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        FaceButton(
            "Y", PadColors.KeyY, pressed.contains(GamepadButton.Y),
            Modifier.align(Alignment.TopCenter)
        ) { onPress(GamepadButton.Y, it) }
        FaceButton(
            "A", PadColors.KeyA, pressed.contains(GamepadButton.A),
            Modifier.align(Alignment.BottomCenter)
        ) { onPress(GamepadButton.A, it) }
        FaceButton(
            "X", PadColors.KeyX, pressed.contains(GamepadButton.X),
            Modifier.align(Alignment.CenterStart)
        ) { onPress(GamepadButton.X, it) }
        FaceButton(
            "B", PadColors.KeyB, pressed.contains(GamepadButton.B),
            Modifier.align(Alignment.CenterEnd)
        ) { onPress(GamepadButton.B, it) }
    }
}

@Composable
private fun FaceButton(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    onDown: (Boolean) -> Unit,
) {
    BlindKey(
        label = label,
        modifier = modifier.size(PadSpace.TouchMin),
        shape = CircleShape,
        fill = color,
        labelColor = PadColors.OnBrand,
        fontSize = PadFont.H1,
        fontWeight = FontWeight.Bold,
        onDown = onDown
    )
}

/** 连体十字键：3×3 实色方向块 + 中央凹块，方向区用图形级 6dp 圆角。 */
@Composable
private fun DpadControl(onDirection: (Dpad) -> Unit) {
    var current by remember { mutableStateOf(Dpad.NEUTRAL) }
    fun set(direction: Dpad) {
        current = direction
        onDirection(direction)
    }
    val cell = 44.dp
    Column(verticalArrangement = Arrangement.spacedBy(PadRadius.GraphicTiny)) {
        Row {
            Spacer(Modifier.size(cell))
            BlindKey("↑", modifier = Modifier.size(cell), shape = PadShapes.Graphic,
                fontSize = PadFont.Caption, fill = if (current == Dpad.N) PadColors.ControlPressed else PadColors.ControlSolid,
                onDown = { set(if (it) Dpad.N else Dpad.NEUTRAL) })
            Spacer(Modifier.size(cell))
        }
        Row {
            BlindKey("←", modifier = Modifier.size(cell), shape = PadShapes.Graphic,
                fontSize = PadFont.Caption, fill = if (current == Dpad.W) PadColors.ControlPressed else PadColors.ControlSolid,
                onDown = { set(if (it) Dpad.W else Dpad.NEUTRAL) })
            Box(
                modifier = Modifier
                    .size(cell)
                    .padding(PadRadius.GraphicTiny)
                    .clip(PadShapes.GraphicTiny)
                    .background(PadColors.BgDeep)
                    .border(PadSpace.Stroke, PadColors.GlassBorder, PadShapes.GraphicTiny)
            )
            BlindKey("→", modifier = Modifier.size(cell), shape = PadShapes.Graphic,
                fontSize = PadFont.Caption, fill = if (current == Dpad.E) PadColors.ControlPressed else PadColors.ControlSolid,
                onDown = { set(if (it) Dpad.E else Dpad.NEUTRAL) })
        }
        Row {
            Spacer(Modifier.size(cell))
            BlindKey("↓", modifier = Modifier.size(cell), shape = PadShapes.Graphic,
                fontSize = PadFont.Caption, fill = if (current == Dpad.S) PadColors.ControlPressed else PadColors.ControlSolid,
                onDown = { set(if (it) Dpad.S else Dpad.NEUTRAL) })
            Spacer(Modifier.size(cell))
        }
    }
}
