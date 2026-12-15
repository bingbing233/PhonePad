package com.abeing.phonepad.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.DescriptorInfo
import com.abeing.phonepad.hid.HidMode
import com.abeing.phonepad.hid.HidStatus
import com.abeing.phonepad.ui.theme.PadBackgroundBrush
import com.abeing.phonepad.ui.theme.PadBrandBrush
import com.abeing.phonepad.ui.theme.PadColors
import com.abeing.phonepad.ui.theme.PadFont
import com.abeing.phonepad.ui.theme.PadShapes
import com.abeing.phonepad.ui.theme.PadSpace

/** 顶栏切换条的 4 个形态；PPT 遥控复用 KEYBOARD 描述符，故映射到同一 HidMode。 */
enum class PadMode(val label: String, val hidMode: HidMode) {
    GAMEPAD("手柄", HidMode.GAMEPAD),
    TOUCHPAD("触控板", HidMode.TOUCHPAD),
    KEYBOARD("键盘", HidMode.KEYBOARD),
    PRESENTER("PPT", HidMode.KEYBOARD),
}

private const val PREFS_NAME = "phonepad_prefs"
private const val KEY_SUPPRESS_WARNING = "switch_warning_suppressed"

private fun warningSuppressed(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_SUPPRESS_WARNING, false)

private fun suppressWarning(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit().putBoolean(KEY_SUPPRESS_WARNING, true).apply()
}

/** 从任意 Context 向上找到 Activity（用于操作窗口系统栏）。 */
internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * 5 屏共用的页面骨架（G2 顶栏契约 + G4 切换预警）。
 * 玻璃只做背景、顶栏、卡片、说明层；可点控件一律实色。
 */
@Composable
fun PhonePadScaffold(
    current: PadMode?,
    controller: BluetoothHidController,
    haptic: HapticController,
    onHome: () -> Unit,
    onNavigate: (PadMode) -> Unit,
    onRequestStart: () -> Unit = {},
    content: @Composable BoxScope.(isFullscreen: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val status by controller.status.collectAsState(initial = HidStatus.Idle)
    val hidMode by controller.mode.collectAsState(initial = HidMode.GAMEPAD)
    val activeDescriptor by controller.activeDescriptor.collectAsState(initial = null)
    var isFullscreen by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf<PadMode?>(null) }
    var suppress by remember { mutableStateOf(warningSuppressed(context)) }

    fun toggleFullscreen() {
        val activity = context.findActivity() ?: return
        val window = activity.window
        val insets = WindowInsetsControllerCompat(window, window.decorView)
        val next = !isFullscreen
        isFullscreen = next
        if (next) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            insets.hide(WindowInsetsCompat.Type.systemBars())
            insets.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            WindowCompat.setDecorFitsSystemWindows(window, true)
            insets.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** 描述符会变化且未勾选「不再提示」时，先弹预警再导航。 */
    fun select(target: PadMode) {
        if (target == current) return
        if (target.hidMode != hidMode && !suppress) {
            pendingMode = target
        } else {
            onNavigate(target)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PadBackgroundBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(top = if (isFullscreen) PadSpace.S5 else 0.dp)
        ) {
            content(isFullscreen)
        }

        TopBarContract(
            current = current,
            status = status,
            descriptor = activeDescriptor,
            hapticEnabled = haptic.enabled,
            isFullscreen = isFullscreen,
            onToggleHaptic = { haptic.toggle() },
            onHome = onHome,
            onFullscreen = ::toggleFullscreen,
            onSelect = ::select,
            onRequestStart = onRequestStart,
            modifier = Modifier
                .align(Alignment.TopStart)
                .safeDrawingPadding()
                .padding(top = if (isFullscreen) PadSpace.S5 else 0.dp)
        )

        pendingMode?.let { target ->
            SwitchWarningOverlay(
                onConfirm = {
                    onNavigate(target)
                    pendingMode = null
                },
                onDismiss = { pendingMode = null },
                onSuppress = {
                    suppressWarning(context)
                    suppress = true
                    onNavigate(target)
                    pendingMode = null
                }
            )
        }
    }
}

/** 统一顶栏：左「主页」/ 中「4 形态切换条」/ 右「状态胶囊 · 震动 · 全屏」，56dp 高。 */
@Composable
private fun TopBarContract(
    current: PadMode?,
    status: HidStatus,
    descriptor: DescriptorInfo?,
    hapticEnabled: Boolean,
    isFullscreen: Boolean,
    onToggleHaptic: () -> Unit,
    onHome: () -> Unit,
    onFullscreen: () -> Unit,
    onSelect: (PadMode) -> Unit,
    onRequestStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(PadSpace.TopBar)
            .background(PadColors.GlassFill)
            .padding(horizontal = PadSpace.S3)
            // 顶栏空白区吞掉指针事件，避免穿透到下方全屏手势面
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
    ) {
        BlindKey(
            label = "主页",
            modifier = Modifier.heightIn(min = 44.dp).widthIn(min = PadSpace.TouchMin),
            shape = PadShapes.Control,
            selected = current == null,
            onTap = onHome
        )
        ModeSwitcher(current = current, onSelect = onSelect)
        Box(modifier = Modifier.weight(1f))
        StatusCapsule(status = status, descriptor = descriptor, onClick = onRequestStart)
        BlindKey(
            label = if (hapticEnabled) "震动 开" else "震动 关",
            modifier = Modifier.heightIn(min = 44.dp).widthIn(min = PadSpace.TouchMin),
            shape = PadShapes.Control,
            fontSize = PadFont.Micro,
            labelColor = if (hapticEnabled) PadColors.TextPrimary else PadColors.TextSecondary,
            onTap = onToggleHaptic
        )
        BlindKey(
            label = if (isFullscreen) "退出全屏" else "全屏",
            modifier = Modifier.heightIn(min = 44.dp).widthIn(min = PadSpace.TouchMin),
            shape = PadShapes.Control,
            fontSize = PadFont.Micro,
            onTap = onFullscreen
        )
    }
}

/** 4 项形态切换条，每项 ≥ 56×44dp，选中项为品牌渐变胶囊 + 深字。 */
@Composable
internal fun ModeSwitcher(
    current: PadMode?,
    onSelect: (PadMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(PadShapes.Pill)
            .background(PadColors.GlassFill)
            .border(PadSpace.Stroke, PadColors.GlassBorder, PadShapes.Pill)
            .padding(PadSpace.S1),
        horizontalArrangement = Arrangement.spacedBy(PadSpace.S1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PadMode.entries.forEach { mode ->
            val selected = mode == current
            BlindKey(
                label = mode.label,
                modifier = Modifier.heightIn(min = 44.dp).widthIn(min = PadSpace.TouchMin),
                shape = PadShapes.Pill,
                selected = selected,
                fontSize = PadFont.Micro,
                labelColor = PadColors.TextPrimary,
                onTap = { onSelect(mode) }
            )
        }
    }
}

/** 四态连接状态胶囊：语义色 + 实心点 + 文案（附带当前真实生效的描述符），主题渐变不进入。 */
@Composable
internal fun StatusCapsule(
    status: HidStatus,
    modifier: Modifier = Modifier,
    descriptor: DescriptorInfo? = null,
    onClick: () -> Unit = {},
) {
    val baseText = when (status) {
        HidStatus.Idle -> "尚未启动"
        HidStatus.Unsupported -> "设备不支持蓝牙 HID"
        HidStatus.PermissionDenied -> "缺少蓝牙权限"
        HidStatus.BluetoothOff -> "蓝牙未开启"
        HidStatus.Registering -> "正在注册 HID"
        HidStatus.Registered -> "已就绪，请在电脑蓝牙设置中配对"
        is HidStatus.Connected -> "已连接：${status.deviceName}"
        HidStatus.Error -> "连接已断开"
    }
    // 描述符已确认注册（或注册请求已发出）时，把"电脑当前看到的设备"亮出来
    val text = if (descriptor != null) "$baseText · ${descriptor.shortLabel}" else baseText
    val (dotColor, _) = when (status) {
        HidStatus.Idle -> PadColors.Idle to ""
        HidStatus.Unsupported -> PadColors.Danger to ""
        HidStatus.PermissionDenied -> PadColors.Warning to ""
        HidStatus.BluetoothOff -> PadColors.Danger to ""
        HidStatus.Registering -> PadColors.Warning to ""
        HidStatus.Registered -> PadColors.Warning to ""
        is HidStatus.Connected -> PadColors.Success to ""
        HidStatus.Error -> PadColors.Danger to ""
    }
    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(PadShapes.Pill)
            .background(PadColors.GlassFill)
            .border(PadSpace.Stroke, PadColors.GlassBorder, PadShapes.Pill)
            .padding(horizontal = PadSpace.S3)
            .semantics { contentDescription = "连接状态：$text" }
            .pointerInput(Unit) {
                // 四态各有动作：未连接时点击状态胶囊即发起授权与注册
                detectTapGestures(onTap = { if (status !is HidStatus.Connected) onClick() })
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(PadShapes.Pill)
                .background(dotColor)
        )
        Text(text = text, color = PadColors.TextPrimary, fontSize = PadFont.Micro)
    }
}

/**
 * 盲操可点控件：实色填充、≥56dp 由调用方保证、press 态同时有 scale .94 与明度变化、
 * 带 contentDescription。onDown 用于手柄按键（按下/抬起成对），onTap 用于普通点击。
 */
@Composable
internal fun BlindKey(
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = PadShapes.Control,
    fill: Color = PadColors.ControlSolid,
    labelColor: Color = PadColors.TextPrimary,
    fontSize: TextUnit = PadFont.Caption,
    fontWeight: FontWeight = FontWeight.SemiBold,
    selected: Boolean = false,
    haptic: HapticController? = LocalHaptic.current,
    onTap: (() -> Unit)? = null,
    onDown: ((Boolean) -> Unit)? = null,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(90)
    )
    val background: Brush = when {
        selected -> PadBrandBrush
        pressed -> SolidColor(PadColors.ControlPressed)
        else -> SolidColor(fill)
    }
    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(background)
            .border(PadSpace.Stroke, PadColors.GlassBorder, shape)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        val released = if (onDown != null) {
                            haptic?.keyPress()
                            onDown(true)
                            val r = tryAwaitRelease()
                            haptic?.keyRelease()
                            onDown(false)
                            r
                        } else {
                            tryAwaitRelease()
                        }
                        pressed = false
                        if (released) onTap?.let {
                            haptic?.keyPress()
                            it()
                            haptic?.keyRelease()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) PadColors.OnBrand else labelColor,
            fontSize = fontSize,
            fontWeight = fontWeight
        )
    }
}

/** 玻璃承载层：只用于背景、顶栏、卡片、说明层，不得落在可点控件上。 */
@Composable
internal fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = PadShapes.Card,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(PadColors.GlassFill)
            .border(PadSpace.Stroke, PadColors.GlassBorder, shape),
        content = content
    )
}

/** 切换形态前的重新配对预警，宽 420dp，可「不再提示」。 */
@Composable
private fun SwitchWarningOverlay(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onSuppress: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        GlassPanel(modifier = Modifier.width(420.dp), shape = PadShapes.Surface) {
            Column(modifier = Modifier.padding(PadSpace.S5)) {
                Text(
                    text = "切换形态后，部分电脑需要删除配对重新连接。继续？",
                    color = PadColors.TextPrimary,
                    fontSize = PadFont.H2,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.padding(top = PadSpace.S4),
                    horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
                ) {
                    BlindKey(
                        label = "继续切换",
                        modifier = Modifier.heightIn(min = PadSpace.TouchMin).weight(1f),
                        selected = true,
                        onTap = onConfirm
                    )
                    BlindKey(
                        label = "取消",
                        modifier = Modifier.heightIn(min = PadSpace.TouchMin).weight(1f),
                        onTap = onDismiss
                    )
                }
                Row(
                    modifier = Modifier
                        .padding(top = PadSpace.S3)
                        .semantics { contentDescription = "不再提示" }
                        .pointerInput(Unit) { detectTapGestures(onTap = { onSuppress() }) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(PadShapes.GraphicTiny)
                            .background(PadColors.ControlSolid)
                            .border(PadSpace.Stroke, PadColors.GlassBorder, PadShapes.GraphicTiny)
                    )
                    Text(
                        text = "不再提示",
                        color = PadColors.TextSecondary,
                        fontSize = PadFont.Micro
                    )
                }
            }
        }
    }
}
