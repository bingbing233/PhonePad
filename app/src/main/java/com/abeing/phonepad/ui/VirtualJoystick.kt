package com.abeing.phonepad.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Xbox 风格虚拟摇杆：深色环形刻度凹槽 + 立体防滑摇杆头。
 * 触点在圆形区域内拖动，输出归一化到 -1..1 的 (x, y)，松手自动回中。
 * y 向上为正（打包时由 GamepadState 取反）。
 */
@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 136.dp,
    haptic: HapticController? = LocalHaptic.current,
    onMove: (x: Float, y: Float) -> Unit,
) {
    var knob by remember { mutableStateOf(Offset.Zero) } // 归一化 -1..1
    val radiusPx = remember { mutableStateOf(1f) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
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
                        // 仅在方向跨入新扇区（45°）时震动一次，固定方向保持不震
                        val intensity = hypot(nx, ny)
                        val angleDeg = Math.toDegrees(atan2(ny.toDouble(), nx.toDouble())).toFloat()
                        haptic?.stickDirection(intensity, angleDeg)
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
                    haptic?.stickReset()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 凹槽底座：外环 + 内凹 + 环形刻度
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f
            // 外圈金属环
            drawCircle(Color(0xFF3A3E42), radius = r * 0.99f)
            drawCircle(Color(0xFF232629), radius = r * 0.94f)
            // 内凹深槽
            drawCircle(Color(0xFF0C0E0F), radius = r * 0.72f)
            // 环形刻度
            for (i in 0 until 16) {
                val angle = (i * 22.5f) * (Math.PI.toFloat() / 180f)
                val inner = r * 0.79f
                val outer = r * 0.9f
                drawLine(
                    color = Color.White.copy(alpha = 0.16f),
                    start = Offset(c.x + cos(angle) * inner, c.y + sin(angle) * inner),
                    end = Offset(c.x + cos(angle) * outer, c.y + sin(angle) * outer),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
            // 槽底微光
            drawCircle(Color(0xFF14171A), radius = r * 0.6f)
        }

        // 摇杆头：立体渐变 + 边缘防滑纹 + 中心凹盘
        val knobSize = size * 0.46f
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (knob.x * radiusPx.value * 0.72f).toInt(),
                        (-knob.y * radiusPx.value * 0.72f).toInt()
                    )
                }
                .size(knobSize)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val r = this.size.minDimension / 2f
                // 落影
                drawCircle(
                    Color.Black.copy(alpha = 0.55f),
                    radius = r * 0.98f,
                    center = Offset(c.x, c.y + r * 0.12f)
                )
                // 主体：上亮下暗的立体渐变
                drawCircle(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF61666C), Color(0xFF33373B), Color(0xFF16191C)),
                        center = Offset(c.x - r * 0.25f, c.y - r * 0.3f),
                        radius = r * 1.5f
                    ),
                    radius = r * 0.94f
                )
                // 边缘高光
                drawCircle(
                    Color.White.copy(alpha = 0.1f),
                    radius = r * 0.88f,
                    center = c
                )
                // 防滑放射纹
                for (i in 0 until 12) {
                    val angle = (i * 30f) * (Math.PI.toFloat() / 180f)
                    val inner = r * 0.62f
                    val outer = r * 0.84f
                    drawLine(
                        color = Color.Black.copy(alpha = 0.35f),
                        start = Offset(c.x + cos(angle) * inner, c.y + sin(angle) * inner),
                        end = Offset(c.x + cos(angle) * outer, c.y + sin(angle) * outer),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round
                    )
                }
                // 中心凹盘
                drawCircle(Color(0xFF101214), radius = r * 0.56f, center = c)
                drawCircle(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF2B2F33), Color(0xFF0D0F11)),
                        center = Offset(c.x, c.y - r * 0.1f),
                        radius = r * 0.6f
                    ),
                    radius = r * 0.5f,
                    center = c
                )
            }
        }
    }
}
