package com.abeing.phonepad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.ui.theme.PadColors
import com.abeing.phonepad.ui.theme.PadFont
import com.abeing.phonepad.ui.theme.PadShapes
import com.abeing.phonepad.ui.theme.PadSpace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/** 点按判定：总位移小于 tapSlop 且时长小于该值视为点按（左键 / 右键）。 */
private const val TAP_MAX_MS = 220L

/** 滚轮换算：双指每滑动多少像素产生一格滚轮增量。 */
private const val WHEEL_DIVIDER = 40f

/** 固定灵敏度（灵敏度滑条已移除）。 */
private const val DEFAULT_SENSITIVITY = 1.0f

/**
 * 触控板：全屏凹陷手势面 + 顶部悬浮控件 + 底部实时反馈。
 * 手势面是实色交互面而非玻璃；玻璃只用于顶栏、反馈条等承载层。
 */
@Composable
fun TouchpadScreen(
    controller: BluetoothHidController,
    onBackToHome: () -> Unit,
    onNavigate: (PadMode) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = remember { HapticController(context) }
    val startHid = rememberHidStartAction(controller)
    var lastGesture by remember { mutableStateOf("等待手势…") }
    val scope = rememberCoroutineScope()

    fun holdLeft(down: Boolean) {
        controller.setMouseButtons(left = down, right = false)
        if (down) haptic.keyPress()
    }
    fun tapLeft() {
        scope.launch {
            holdLeft(true)
            delay(70)
            holdLeft(false)
        }
    }
    fun tapRight() {
        scope.launch {
            controller.setMouseButtons(left = false, right = true)
            haptic.keyPress()
            delay(70)
            controller.setMouseButtons(left = false, right = false)
        }
    }

    PhonePadScaffold(
        current = PadMode.TOUCHPAD,
        controller = controller,
        haptic = haptic,
        onHome = onBackToHome,
        onNavigate = onNavigate,
        onRequestStart = { startHid(null) }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 全屏手势面：凹陷实色面 + 1px 内描边
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = PadSpace.TopBar + PadSpace.S3,
                        start = PadSpace.S3,
                        end = PadSpace.S3,
                        bottom = PadSpace.S3
                    )
                    .clip(PadShapes.Card)
                    .background(PadColors.BgRaised)
                    .border(PadSpace.Stroke, PadColors.GlassBorder, PadShapes.Card)
                    .pointerInput(Unit) {
                        touchpadGestures(
                            sensitivity = { DEFAULT_SENSITIVITY },
                            onMove = { dx, dy -> controller.addMouseDelta(dx, dy) },
                            onWheel = { delta -> controller.addMouseWheel(delta) },
                            onLeftHold = ::holdLeft,
                            onLeftTap = ::tapLeft,
                            onRightTap = ::tapRight,
                            onGesture = { lastGesture = it },
                        )
                    }
            )

            // 中央提示与实时手势文本（无指针输入，手势可穿透）
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "触控板",
                    color = PadColors.GlassBorder,
                    fontSize = PadFont.Display,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = lastGesture,
                    color = PadColors.BrandLite,
                    fontSize = PadFont.H2
                )
            }

            // 顶部悬浮控件：区域内空白指针事件全部吞掉，防止误触发鼠标点击
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        top = PadSpace.TopBar + PadSpace.S2,
                        start = PadSpace.S3,
                        end = PadSpace.S3
                    )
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
                    label = "左键",
                    modifier = Modifier.heightIn(min = PadSpace.TouchMin).widthIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Micro,
                    onTap = { tapLeft() }
                )
                BlindKey(
                    label = "右键",
                    modifier = Modifier.heightIn(min = PadSpace.TouchMin).widthIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Micro,
                    onTap = { tapRight() }
                )
                BlindKey(
                    label = "滚轮 +",
                    modifier = Modifier.heightIn(min = PadSpace.TouchMin).widthIn(min = PadSpace.TouchMin),
                    fontSize = PadFont.Micro,
                    onTap = { controller.addMouseWheel(1f) }
                )
                Box(modifier = Modifier.weight(1f))
                Text(
                    text = "灵敏度 1.0",
                    color = PadColors.TextSecondary,
                    fontSize = PadFont.Micro
                )
            }

            // 手势说明（可穿透）
            Text(
                text = "单指移动 · 点按左键 · 双指点按右键 · 双指滑动滚轮 · 长按拖动",
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = PadSpace.S6),
                color = PadColors.TextSecondary,
                fontSize = PadFont.Micro
            )

            // 底部实时反馈条
            GlassPanel(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(PadSpace.S3),
                shape = PadShapes.Control
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = PadSpace.S4, vertical = PadSpace.S2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PadSpace.S3)
                ) {
                    Text(text = "实时手势", color = PadColors.TextSecondary, fontSize = PadFont.Micro)
                    Text(
                        text = lastGesture,
                        color = PadColors.BrandLite,
                        fontSize = PadFont.H2,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(text = "灵敏度 1.0", color = PadColors.TextSecondary, fontSize = PadFont.Micro)
                }
            }
        }
    }
}

/**
 * 触控板手势识别：
 *  - 单指滑动：光标相对移动
 *  - 单指点按（短且位移小）：左键单击
 *  - 单指长按（超过系统长按时长且未移动）：按下左键进入拖拽，抬起释放
 *  - 双指同步滑动：滚轮（上下）
 *  - 双指点按：右键单击
 */
private suspend fun PointerInputScope.touchpadGestures(
    sensitivity: () -> Float,
    onMove: (Float, Float) -> Unit,
    onWheel: (Float) -> Unit,
    onLeftHold: (Boolean) -> Unit,
    onLeftTap: () -> Unit,
    onRightTap: () -> Unit,
    onGesture: (String) -> Unit,
) {
    val tapSlop = viewConfiguration.touchSlop * 2f
    val longPressMs = viewConfiguration.longPressTimeoutMillis

    awaitEachGesture {
        // requireUnconsumed=true：顶部悬浮按钮层消费掉的按下不会触发触控板手势
        val down = awaitFirstDown()
        val startTime = down.uptimeMillis
        var totalMove = 0f
        var isTwoFinger = false
        var leftHeld = false
        var twoFingerMove = 0f
        var endTime = startTime

        while (true) {
            // 关键：手指按住不动时系统不会产生任何指针事件，awaitPointerEvent
            // 会一直阻塞，长按判定永远没机会执行。这里用超时兜底——等待事件
            // 超过 longPressMs 仍无事件且未移动，直接进入左键拖拽状态。
            val pendingLongPress = !isTwoFinger && !leftHeld && totalMove <= tapSlop
            val event = if (pendingLongPress) {
                withTimeoutOrNull(longPressMs) { awaitPointerEvent() }
            } else {
                awaitPointerEvent()
            }
            if (event == null) {
                // 超时：按下后 longPressMs 内手指未动，进入拖拽
                leftHeld = true
                onLeftHold(true)
                onGesture("拖拽中…")
                continue
            }
            val pressed = event.changes.filter { it.pressed }
            endTime = event.changes.maxOf { it.uptimeMillis }
            if (pressed.isEmpty()) break

            if (pressed.size >= 2) {
                // 进入双指手势：取消拖拽状态
                if (!isTwoFinger) {
                    isTwoFinger = true
                    if (leftHeld) {
                        leftHeld = false
                        onLeftHold(false)
                        onGesture("拖拽取消")
                    }
                    twoFingerMove = 0f
                }
                // 双指滚动：取所有手指的平均纵向位移
                var sumY = 0f
                pressed.forEach { change: PointerInputChange ->
                    val c = change.positionChange()
                    sumY += c.y
                    twoFingerMove += c.getDistance()
                }
                if (abs(sumY) > 0.01f) {
                    val wheel = -sumY / WHEEL_DIVIDER
                    onWheel(wheel)
                    pressed.forEach { it.consume() }
                }
            } else {
                val change = pressed[0].positionChange()
                val move = change.getDistance()
                totalMove += move
                if (!isTwoFinger) {
                    when {
                        leftHeld -> {
                            onMove(change.x * sensitivity(), change.y * sensitivity())
                            if (move > 0f) pressed.forEach { it.consume() }
                        }
                        totalMove > tapSlop -> {
                            onMove(change.x * sensitivity(), change.y * sensitivity())
                            if (move > 0f) pressed.forEach { it.consume() }
                        }
                        // 长按未动进入拖拽的场景已由上方 awaitPointerEvent 的超时兜底处理
                    }
                }
            }
        }

        // 手势结束判定
        val duration = endTime - startTime
        if (isTwoFinger) {
            if (twoFingerMove <= tapSlop && duration < TAP_MAX_MS) {
                onRightTap()
                onGesture("右键")
            } else {
                onGesture("滚轮")
            }
        } else if (leftHeld) {
            onLeftHold(false)
            onGesture("拖拽结束")
        } else if (totalMove <= tapSlop && duration < TAP_MAX_MS) {
            onLeftTap()
            onGesture("左键")
        } else {
            onGesture("移动光标")
        }
    }
}
