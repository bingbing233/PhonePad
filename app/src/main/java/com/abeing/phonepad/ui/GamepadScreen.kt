package com.abeing.phonepad.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.Dpad
import com.abeing.phonepad.hid.GamepadButton
import com.abeing.phonepad.hid.GamepadState
import com.abeing.phonepad.hid.HidStatus

@Composable
fun GamepadScreen(controller: BluetoothHidController) {
    val context = LocalContext.current
    val hidStatus by controller.status.collectAsState(initial = HidStatus.Idle)
    var state by remember { mutableStateOf(GamepadState()) }

    // 每次状态变化同步给控制器（由其内部循环以 60Hz 发送）
    androidx.compose.runtime.LaunchedEffect(state) {
        controller.updateState(state)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            controller.start()
        } else {
            Toast.makeText(context, "需要蓝牙权限才能模拟手柄", Toast.LENGTH_SHORT).show()
        }
    }

    fun startWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        } else {
            controller.start()
        }
    }

    val connected = hidStatus is HidStatus.Connected
    val statusText = when (hidStatus) {
        HidStatus.Idle -> "尚未启动"
        HidStatus.Unsupported -> "设备不支持蓝牙 HID（需 Android 9+）"
        HidStatus.PermissionDenied -> "缺少蓝牙权限，请点击下方按钮授权"
        HidStatus.BluetoothOff -> "蓝牙未开启"
        HidStatus.Registering -> "正在注册手柄…"
        HidStatus.Registered -> "已就绪 · 请在电脑蓝牙设置中搜索 PhonePad 配对"
        is HidStatus.Connected -> "已连接：${(hidStatus as HidStatus.Connected).deviceName}"
        HidStatus.Error -> "注册失败（可能已有其他 HID 应用占用，或退到了后台）"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1A0B2E), Color(0xFF2D1B4E), Color(0xFF1A0B2E))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusBanner(text = statusText, connected = connected, modifier = Modifier.fillMaxWidth())

            Spacer(modifier = Modifier.height(8.dp))

            if (!connected) {
                Button(
                    onClick = { startWithPermission() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF9B6DFF),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text("启动手柄 / 授权蓝牙")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左：D-pad + 左摇杆
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    DpadControl(onDirection = {
                        state = state.copy(dpad = it)
                    })
                    Spacer(modifier = Modifier.height(14.dp))
                    VirtualJoystick(
                        onMove = { x, y -> state = state.copy(leftStickX = x, leftStickY = y) }
                    )
                }

                // 中：肩键 + 扳机 + 系统键
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.heightIn(min = 280.dp)
                ) {
                    Row {
                        HoldButton("LB", state.buttons.contains(GamepadButton.LB)) {
                            state = state.setButton(GamepadButton.LB, it)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        HoldButton("LT", state.leftTrigger > 0.5f) {
                            state = state.copy(leftTrigger = if (it) 1f else 0f)
                        }
                    }
                    HoldButton("VIEW", state.buttons.contains(GamepadButton.VIEW)) {
                        state = state.setButton(GamepadButton.VIEW, it)
                    }
                    HoldButton("MENU", state.buttons.contains(GamepadButton.MENU)) {
                        state = state.setButton(GamepadButton.MENU, it)
                    }
                    HoldButton("HOME", state.home) {
                        state = state.copy(home = it)
                    }
                    Row {
                        HoldButton("RT", state.rightTrigger > 0.5f) {
                            state = state.copy(rightTrigger = if (it) 1f else 0f)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        HoldButton("RB", state.buttons.contains(GamepadButton.RB)) {
                            state = state.setButton(GamepadButton.RB, it)
                        }
                    }
                }

                // 右：ABXY + 右摇杆
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    FaceButtons(
                        pressed = state.buttons,
                        onPress = { btn, down -> state = state.setButton(btn, down) }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    VirtualJoystick(
                        onMove = { x, y -> state = state.copy(rightStickX = x, rightStickY = y) }
                    )
                }
            }
        }
    }
}

private fun GamepadState.setButton(button: GamepadButton, down: Boolean): GamepadState = copy(
    buttons = if (down) buttons + button else buttons - button
)

@Composable
private fun StatusBanner(text: String, connected: Boolean, modifier: Modifier = Modifier) {
    val color = if (connected) Color(0xFF7BE0A0) else Color(0xFFFFB4C8)
    Box(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FaceButtons(
    pressed: Set<GamepadButton>,
    onPress: (GamepadButton, Boolean) -> Unit,
) {
    Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
        HoldButton("Y", pressed.contains(GamepadButton.Y), Color(0xFFFFD166),
            Modifier.align(Alignment.TopCenter)) { onPress(GamepadButton.Y, it) }
        HoldButton("A", pressed.contains(GamepadButton.A), Color(0xFF7BE0A0),
            Modifier.align(Alignment.BottomCenter)) { onPress(GamepadButton.A, it) }
        HoldButton("X", pressed.contains(GamepadButton.X), Color(0xFF6FB7FF),
            Modifier.align(Alignment.CenterStart)) { onPress(GamepadButton.X, it) }
        HoldButton("B", pressed.contains(GamepadButton.B), Color(0xFFFF8FA8),
            Modifier.align(Alignment.CenterEnd)) { onPress(GamepadButton.B, it) }
    }
}

@Composable
private fun DpadControl(onDirection: (Dpad) -> Unit) {
    var current by remember { mutableStateOf(Dpad.NEUTRAL) }
    fun set(direction: Dpad) {
        current = direction
        onDirection(direction)
    }
    val cell = 42.dp
    Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        HoldButton("▲", current == Dpad.N, size = cell,
            modifier = Modifier.align(Alignment.TopCenter)) {
            set(if (it) Dpad.N else Dpad.NEUTRAL)
        }
        HoldButton("▼", current == Dpad.S, size = cell,
            modifier = Modifier.align(Alignment.BottomCenter)) {
            set(if (it) Dpad.S else Dpad.NEUTRAL)
        }
        HoldButton("◀", current == Dpad.W, size = cell,
            modifier = Modifier.align(Alignment.CenterStart)) {
            set(if (it) Dpad.W else Dpad.NEUTRAL)
        }
        HoldButton("▶", current == Dpad.E, size = cell,
            modifier = Modifier.align(Alignment.CenterEnd)) {
            set(if (it) Dpad.E else Dpad.NEUTRAL)
        }
    }
}

/**
 * 按住型按键：按下回调 onDown(true)，松手回调 onDown(false)。
 * 相比点按切换更贴近真实手柄，短按也能被 60Hz 发送循环捕捉到。
 */
@Composable
private fun HoldButton(
    label: String,
    pressed: Boolean,
    color: Color = Color(0xFFC9A6FF),
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
    onDown: (Boolean) -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(if (pressed) color else Color.White.copy(alpha = 0.14f))
            .border(
                1.dp,
                if (pressed) Color.White.copy(alpha = 0.8f) else color.copy(alpha = 0.5f),
                CircleShape
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onDown(true)
                        tryAwaitRelease()
                        onDown(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (pressed) Color(0xFF1A0B2E) else Color.White,
            fontSize = if (label.length <= 1) 16.sp else 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}
