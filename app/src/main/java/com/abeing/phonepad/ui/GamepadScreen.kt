package com.abeing.phonepad.ui

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import kotlin.math.cos
import kotlin.math.sin

// Xbox 经典配色
internal val XboxGreen = Color(0xFF107C10)
internal val XboxGreenLite = Color(0xFF6DBE24)
private val BtnA = Color(0xFF5CBA2F)
private val BtnB = Color(0xFFE0392E)
private val BtnX = Color(0xFF2E7BC4)
private val BtnY = Color(0xFFF2B01E)
private val ShellDark = Color(0xFF1C1F22)
private val ShellLite = Color(0xFF3A3F44)

@Composable
fun GamepadScreen(
    controller: BluetoothHidController,
    onOpenTouchpad: () -> Unit = {},
) {
    val context = LocalContext.current
    val hidStatus by controller.status.collectAsState(initial = HidStatus.Idle)
    var state by remember { mutableStateOf(GamepadState()) }
    val haptic = remember { HapticController(context) }
    var isFullscreen by remember { mutableStateOf(false) }

    // 每次状态变化同步给控制器（由其内部循环以 60Hz 发送）
    LaunchedEffect(state) {
        controller.updateState(state)
    }

    // 全屏切换：隐藏/恢复系统栏；全屏下摇杆与按键的间距进一步拉大
    fun toggleFullscreen() {
        val activity = context.findActivity() ?: return
        val window = activity.window
        val insetsController = WindowInsetsControllerCompat(window, window.decorView)
        val next = !isFullscreen
        isFullscreen = next
        if (next) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            WindowCompat.setDecorFitsSystemWindows(window, true)
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    val groupGap = if (isFullscreen) 72.dp else 20.dp

    // 请求「蓝牙可被发现」：系统弹窗询问，同意后手机在 DURATION 秒内可被 PC 搜到，
    // 且 App 保持前台（退到系统蓝牙设置页会导致 HID 注册被注销，所以必须在 App 内申请）。
    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val duration = result.resultCode
        if (duration > 0) {
            Toast.makeText(context, "可被发现 $duration 秒 · 请在电脑上搜索手机蓝牙名", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "未开启可被发现，电脑可能搜不到手机", Toast.LENGTH_LONG).show()
        }
        // 无论用户是否同意，都在前台继续注册 HID（可被发现只影响搜索，不影响注册）
        controller.start()
    }

    fun requestDiscoverableAndStart() {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE)
                as? android.bluetooth.BluetoothManager)?.adapter
        if (adapter?.isEnabled == true) {
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
            }
            discoverableLauncher.launch(intent)
        } else {
            Toast.makeText(context, "请先开启手机蓝牙", Toast.LENGTH_SHORT).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            requestDiscoverableAndStart()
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
            requestDiscoverableAndStart()
        }
    }

    val connected = hidStatus is HidStatus.Connected
    val statusText = when (hidStatus) {
        HidStatus.Idle -> "尚未启动"
        HidStatus.Unsupported -> "设备不支持蓝牙 HID（需 Android 9+）"
        HidStatus.PermissionDenied -> "缺少蓝牙权限，请点击下方按钮授权"
        HidStatus.BluetoothOff -> "蓝牙未开启"
        HidStatus.Registering -> "正在注册手柄…"
        HidStatus.Registered -> "已就绪 · 请在电脑蓝牙设置中搜索本机蓝牙名配对"
        is HidStatus.Connected -> "已连接：${(hidStatus as HidStatus.Connected).deviceName}"
        HidStatus.Error -> "注册失败（可能已有其他 HID 应用占用，或退到了后台）"
    }

    CompositionLocalProvider(LocalHaptic provides haptic) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0D1012), Color(0xFF161A1D), Color(0xFF0D1012))
                    )
                )
        ) {
            // 顶部 Xbox 绿环境光
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(XboxGreen.copy(alpha = 0.16f), Color.Transparent)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isFullscreen) Modifier.safeDrawingPadding() else Modifier)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isFullscreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBanner(text = statusText, connected = connected, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(8.dp))
                        HapticToggle(enabled = haptic.enabled, onToggle = { haptic.toggle() })
                        Spacer(modifier = Modifier.width(8.dp))
                        ModeButton(label = "触控板", onClick = onOpenTouchpad)
                        Spacer(modifier = Modifier.width(8.dp))
                        ModeButton(label = "全屏", onClick = { toggleFullscreen() })
                    }
                }

                if (!connected) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { startWithPermission() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = XboxGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("启动手柄 / 授权蓝牙")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Xbox 非对称布局：左摇杆+十字键 | 中肩键+系统键 | 面键+右摇杆
                // SpaceBetween 让左右两组贴向屏幕两侧，中间系统键列保持居中
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 左：上摇杆 / 下十字键
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.heightIn(min = 250.dp)
                    ) {
                        VirtualJoystick(
                            onMove = { x, y -> state = state.copy(leftStickX = x, leftStickY = y) }
                        )
                        Spacer(modifier = Modifier.height(groupGap))
                        DpadControl(onDirection = { state = state.copy(dpad = it) })
                    }

                    // 中：上肩键 / 下系统键
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.heightIn(min = 250.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ShoulderButton("LT", state.leftTrigger > 0.5f) {
                                state = state.setButton(GamepadButton.LT, it)
                                    .copy(leftTrigger = if (it) 1f else 0f)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            ShoulderButton("LB", state.buttons.contains(GamepadButton.LB)) {
                                state = state.setButton(GamepadButton.LB, it)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            ShoulderButton("RB", state.buttons.contains(GamepadButton.RB)) {
                                state = state.setButton(GamepadButton.RB, it)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            ShoulderButton("RT", state.rightTrigger > 0.5f) {
                                state = state.setButton(GamepadButton.RT, it)
                                    .copy(rightTrigger = if (it) 1f else 0f)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SmallSystemButton(
                                glyph = "≡", label = "VIEW",
                                pressed = state.buttons.contains(GamepadButton.VIEW)
                            ) { state = state.setButton(GamepadButton.VIEW, it) }
                            Spacer(modifier = Modifier.width(16.dp))
                            XboxButton(pressed = state.home) { state = state.copy(home = it) }
                            Spacer(modifier = Modifier.width(16.dp))
                            SmallSystemButton(
                                glyph = "☰", label = "MENU",
                                pressed = state.buttons.contains(GamepadButton.MENU)
                            ) { state = state.setButton(GamepadButton.MENU, it) }
                        }
                        // 全屏后 HOME 键下方出现退出全屏按钮
                        if (isFullscreen) {
                            Spacer(modifier = Modifier.height(10.dp))
                            ModeButton(label = "退出全屏", onClick = { toggleFullscreen() })
                        }
                    }

                    // 右：上面键 / 下摇杆
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.heightIn(min = 250.dp)
                    ) {
                        FaceButtons(
                            pressed = state.buttons,
                            onPress = { btn, down -> state = state.setButton(btn, down) }
                        )
                        Spacer(modifier = Modifier.height(groupGap))
                        VirtualJoystick(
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

/** 从任意 Context 向上找到 Activity（用于操作窗口系统栏）。 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** 模式按钮：全屏 / 退出全屏 / 触控板，深灰描边药丸。 */
@Composable
internal fun ModeButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(XboxGreen.copy(alpha = 0.20f))
            .border(1.dp, XboxGreenLite.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures { onClick() }
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = XboxGreenLite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** 震动开关：Xbox 绿药丸，开=实心发光，关=描边暗色。 */
@Composable
internal fun HapticToggle(enabled: Boolean, onToggle: () -> Unit) {
    val accent = if (enabled) XboxGreenLite else Color(0xFF8A9490)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) XboxGreen.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures { onToggle() }
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (enabled) "震动 开" else "震动 关",
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun StatusBanner(text: String, connected: Boolean, modifier: Modifier = Modifier) {
    val accent = if (connected) XboxGreenLite else Color(0xFFE0B24A)
    Box(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

/** ABXY 菱形四色立体键。 */
@Composable
private fun FaceButtons(
    pressed: Set<GamepadButton>,
    onPress: (GamepadButton, Boolean) -> Unit,
) {
    Box(modifier = Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        FaceButton("Y", BtnY, pressed.contains(GamepadButton.Y),
            Modifier.align(Alignment.TopCenter)) { onPress(GamepadButton.Y, it) }
        FaceButton("A", BtnA, pressed.contains(GamepadButton.A),
            Modifier.align(Alignment.BottomCenter)) { onPress(GamepadButton.A, it) }
        FaceButton("X", BtnX, pressed.contains(GamepadButton.X),
            Modifier.align(Alignment.CenterStart)) { onPress(GamepadButton.X, it) }
        FaceButton("B", BtnB, pressed.contains(GamepadButton.B),
            Modifier.align(Alignment.CenterEnd)) { onPress(GamepadButton.B, it) }
    }
}

@Composable
private fun FaceButton(
    label: String,
    color: Color,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    haptic: HapticController? = LocalHaptic.current,
    onDown: (Boolean) -> Unit,
) {
    val size = 56.dp
    Box(
        modifier = modifier
            .size(size)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        if (pressed) color else color.copy(alpha = 0.82f),
                        color.copy(alpha = 0.55f)
                    ),
                    center = Offset.Zero
                )
            )
            .border(2.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        haptic?.keyPress()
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
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            style = androidx.compose.ui.text.TextStyle(
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = Color.Black.copy(alpha = 0.4f), offset = Offset(0f, 2f), blurRadius = 4f
                )
            )
        )
    }
}

/** 连体十字键：深色十字底座 + 四个透明方向触摸区。 */
@Composable
private fun DpadControl(onDirection: (Dpad) -> Unit) {
    var current by remember { mutableStateOf(Dpad.NEUTRAL) }
    fun set(direction: Dpad) {
        current = direction
        onDirection(direction)
    }
    val box = 132.dp
    Box(modifier = Modifier.size(box), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val arm = w * 0.35f
            val radius = CornerRadius(10f, 10f)
            // 横臂
            drawRoundRect(
                brush = Brush.linearGradient(listOf(ShellLite, ShellDark)),
                topLeft = Offset(0f, cy - arm / 2f),
                size = Size(w, arm),
                cornerRadius = radius
            )
            // 竖臂
            drawRoundRect(
                brush = Brush.linearGradient(listOf(ShellLite, ShellDark)),
                topLeft = Offset(cx - arm / 2f, 0f),
                size = Size(arm, h),
                cornerRadius = radius
            )
            // 中心凹盘
            drawCircle(Color(0xFF0D1012), radius = arm * 0.62f, center = Offset(cx, cy))
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF2A2F33), Color(0xFF0A0C0D)), center = Offset(cx, cy - arm * 0.15f)),
                radius = arm * 0.52f,
                center = Offset(cx, cy)
            )
            // 方向刻线
            for (i in 0 until 4) {
                val angle = (i * 90f) * (Math.PI.toFloat() / 180f)
                drawLine(
                    Color.White.copy(alpha = 0.12f),
                    start = Offset(cx + cos(angle) * arm * 0.72f, cy + sin(angle) * arm * 0.72f),
                    end = Offset(cx + cos(angle) * arm * 0.92f, cy + sin(angle) * arm * 0.92f),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }
        DpadArrow("▲", current == Dpad.N, Modifier.align(Alignment.TopCenter)) {
            set(if (it) Dpad.N else Dpad.NEUTRAL)
        }
        DpadArrow("▼", current == Dpad.S, Modifier.align(Alignment.BottomCenter)) {
            set(if (it) Dpad.S else Dpad.NEUTRAL)
        }
        DpadArrow("◀", current == Dpad.W, Modifier.align(Alignment.CenterStart)) {
            set(if (it) Dpad.W else Dpad.NEUTRAL)
        }
        DpadArrow("▶", current == Dpad.E, Modifier.align(Alignment.CenterEnd)) {
            set(if (it) Dpad.E else Dpad.NEUTRAL)
        }
    }
}

@Composable
private fun DpadArrow(
    glyph: String,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    haptic: HapticController? = LocalHaptic.current,
    onDown: (Boolean) -> Unit,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        haptic?.keyPress()
                        onDown(true)
                        tryAwaitRelease()
                        onDown(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            color = if (pressed) XboxGreenLite else Color(0xFF9AA29D),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** 肩键：深灰立体长条，按下泛 Xbox 绿。 */
@Composable
private fun ShoulderButton(
    label: String,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    haptic: HapticController? = LocalHaptic.current,
    onDown: (Boolean) -> Unit,
) {
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 34.dp)
            .shadow(6.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (pressed) Brush.linearGradient(listOf(XboxGreenLite, XboxGreen))
                else Brush.linearGradient(listOf(ShellLite, ShellDark))
            )
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        haptic?.keyPress()
                        onDown(true)
                        tryAwaitRelease()
                        onDown(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** 小系统键 VIEW / MENU。 */
@Composable
private fun SmallSystemButton(
    glyph: String,
    label: String,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    haptic: HapticController? = LocalHaptic.current,
    onDown: (Boolean) -> Unit,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .shadow(5.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    if (pressed) Brush.radialGradient(listOf(XboxGreenLite, XboxGreen))
                    else Brush.radialGradient(listOf(ShellLite, ShellDark))
                )
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            haptic?.keyPress()
                            onDown(true)
                            tryAwaitRelease()
                            onDown(false)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = Color(0xFF8A9490), fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

/** Xbox 西瓜键（HOME）：绿色发光圆 + 白色 X。 */
@Composable
private fun XboxButton(
    pressed: Boolean,
    modifier: Modifier = Modifier,
    haptic: HapticController? = LocalHaptic.current,
    onDown: (Boolean) -> Unit,
) {
    val box = 60.dp
    Box(
        modifier = modifier
            .size(box)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        haptic?.keyPress()
                        onDown(true)
                        tryAwaitRelease()
                        onDown(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f
            // 发光
            drawCircle(XboxGreen.copy(alpha = if (pressed) 0.45f else 0.28f), radius = r * 0.98f, center = c)
            // 球面
            drawCircle(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2AAE2A), Color(0xFF0B5C0B)),
                    center = Offset(c.x - r * 0.2f, c.y - r * 0.25f)
                ),
                radius = r * 0.78f,
                center = c
            )
            // 经典 Xbox 球标：四条末端带弯勾的臂，旋转对称形成 X 爪
            val armPath = androidx.compose.ui.graphics.Path().apply {
                for (i in 0 until 4) {
                    val rad = Math.toRadians(i * 90.0 + 45.0).toFloat()
                    val ux = cos(rad); val uy = sin(rad)
                    val px = -uy; val py = ux
                    val inner = r * 0.13f
                    val outer = r * 0.58f
                    moveTo(c.x + ux * inner, c.y + uy * inner)
                    lineTo(c.x + ux * outer, c.y + uy * outer)
                    quadraticBezierTo(
                        c.x + ux * outer + px * r * 0.30f,
                        c.y + uy * outer + py * r * 0.30f,
                        c.x + ux * (outer - r * 0.18f) + px * r * 0.46f,
                        c.y + uy * (outer - r * 0.18f) + py * r * 0.46f
                    )
                }
            }
            drawPath(
                armPath,
                Color.White,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = r * 0.14f,
                    cap = StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
        }
    }
}
