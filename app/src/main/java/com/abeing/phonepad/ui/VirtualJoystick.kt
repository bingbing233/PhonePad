package com.abeing.phonepad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * 虚拟摇杆。触点在圆形区域内拖动，输出归一化到 -1..1 的 (x, y)，
 * 松手自动回中。y 向上为正（打包时由 GamepadState 取反）。
 */
@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    onMove: (x: Float, y: Float) -> Unit,
) {
    var knob by remember { mutableStateOf(Offset.Zero) } // 归一化 -1..1

    val radiusPx = remember { mutableStateOf(1f) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .pointerInput(Unit) {
                radiusPx.value = size.toPx() / 2f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val maxR = radiusPx.value * 0.72f

                    fun update(point: Offset) {
                        val dx = point.x - center.x
                        val dy = point.y - center.y
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxR) {
                            Offset(dx / dist * maxR, dy / dist * maxR)
                        } else {
                            Offset(dx, dy)
                        }
                        val nx = (clamped.x / maxR).coerceIn(-1f, 1f)
                        val ny = (-clamped.y / maxR).coerceIn(-1f, 1f)
                        knob = Offset(nx, ny)
                        onMove(nx, ny)
                    }

                    update(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        change.consume()
                        update(change.position)
                    }
                    knob = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 中心十字辅助线
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawLine(
                color = Color.White.copy(alpha = 0.12f),
                start = Offset(c.x, c.y - size.height * 0.18f),
                end = Offset(c.x, c.y + size.height * 0.18f),
                strokeWidth = 2f
            )
            drawLine(
                color = Color.White.copy(alpha = 0.12f),
                start = Offset(c.x - size.width * 0.18f, c.y),
                end = Offset(c.x + size.width * 0.18f, c.y),
                strokeWidth = 2f
            )
        }

        // 摇杆头：按归一化偏移移动，最大位移为半径的 72%
        val knobSize = size * 0.42f
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (knob.x * radiusPx.value * 0.72f).toInt(),
                        (-knob.y * radiusPx.value * 0.72f).toInt()
                    )
                }
                .size(knobSize)
                .clip(CircleShape)
                .background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            Color(0xFFE1B6FF).copy(alpha = 0.9f)
                        )
                    )
                )
        )
    }
}
