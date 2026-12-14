package com.abeing.phonepad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

// 触控板配色沿用 Xbox 深灰主题
private val PadBase = Color(0xFF17191C)
private val PadEdge = Color(0xFF3A3F44)

/** 点按判定：总位移小于 tapSlop 且时长小于该值视为点按（左键 / 右键）。 */
private const val TAP_MAX_MS = 220L

/** 滚轮换算：双指每滑动多少像素产生一格滚轮增量。 */
private const val WHEEL_DIVIDER = 40f

@Composable
fun TouchpadScreen(
    controller: BluetoothHidController,
    onBackToGamepad: () -> Unit,
) {
    val context = LocalContext.current
    val hidStatus by controller.status.collectAsState(initial = HidStatus.Idle)
    val haptic = remember { HapticController(context) }
    var sensitivity by remember { mutableStateOf(1.0f) }
    var lastGesture by remember { mutableStateOf("等待手势…") }

    val scope = rememberCoroutineScope()

    val statusText = when (val s = hidStatus) {
        is HidStatus.Connected -> "已连接 ${s.deviceName}"
        HidStatus.Registered -> "已注册 · 等待电脑连接"
        HidStatus.Registering -> "注册中…"
        HidStatus.BluetoothOff -> "蓝牙未开启"
        HidStatus.PermissionDenied -> "缺少蓝牙权限"
        HidStatus.Unsupported -> "设备不支持 HID"
        HidStatus.Error -> "注册失败，请重试"
        HidStatus.Idle -> "未注册"
    }
    val connected = hidStatus is HidStatus.Connected

    // 左键：拖拽时保持按下；点按时短暂按下再抬起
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // 顶栏：返回手柄 / 状态 / 震动开关
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeButton(label = "← 手柄", onClick = onBackToGamepad)
            Spacer(modifier = Modifier.width(10.dp))
            StatusBanner(text = statusText, connected = connected, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            HapticToggle(enabled = haptic.enabled, onToggle = { haptic.toggle() })
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 触控板主体
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(PadBase, Color(0xFF202429), PadBase)
                    )
                )
                .border(1.dp, PadEdge.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
                .pointerInput(Unit) {
                    touchpadGestures(
                        sensitivity = { sensitivity },
                        onMove = { dx, dy -> controller.addMouseDelta(dx, dy) },
                        onWheel = { delta -> controller.addMouseWheel(delta) },
                        onLeftHold = ::holdLeft,
                        onLeftTap = ::tapLeft,
                        onRightTap = ::tapRight,
                        onGesture = { lastGesture = it },
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "触控板",
                    color = Color.White.copy(alpha = 0.16f),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = lastGesture,
                    color = XboxGreenLite.copy(alpha = 0.75f),
                    fontSize = 13.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 灵敏度
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "灵敏度",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = sensitivity,
                onValueChange = { sensitivity = it },
                valueRange = 0.3f..2.5f,
                colors = SliderDefaults.colors(
                    thumbColor = XboxGreenLite,
                    activeTrackColor = XboxGreen,
                    inactiveTrackColor = PadEdge,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "%.1fx".format(sensitivity),
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "滑动移动光标 · 点按=左键 · 双指点按=右键 · 双指上下滑=滚轮 · 长按后拖动=左键拖拽",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
        )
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
        val down = awaitFirstDown(requireUnconsumed = false)
        val startTime = down.uptimeMillis
        var totalMove = 0f
        var isTwoFinger = false
        var leftHeld = false
        var twoFingerMove = 0f
        var endTime = startTime

        while (true) {
            val event = awaitPointerEvent()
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
                        endTime - startTime >= longPressMs -> {
                            // 长按未动：进入左键拖拽
                            leftHeld = true
                            onLeftHold(true)
                            onGesture("拖拽中…")
                        }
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
