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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.abeing.phonepad.ui.theme.PadColors
import com.abeing.phonepad.ui.theme.PadSpace
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 摇杆井：凹陷实色面（非玻璃），触点在圆形区域内拖动，输出归一化 -1..1 的 (x, y)，松手自动回中。
 * y 向上为正（打包时由 GamepadState 取反）。
 */
@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 136.dp,
    haptic: HapticController? = LocalHaptic.current,
    onMove: (x: Float, y: Float) -> Unit,
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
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
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f
            drawCircle(PadColors.ControlSolid, radius = r * 0.99f)
            drawCircle(PadColors.BgDeep, radius = r * 0.94f)
            drawCircle(PadColors.BgBase, radius = r * 0.72f)
            // 环形刻度，作为拇指定位锚，不做外发光
            for (i in 0 until 16) {
                val angle = (i * 22.5f) * (Math.PI.toFloat() / 180f)
                val inner = r * 0.79f
                val outer = r * 0.9f
                drawLine(
                    color = PadColors.GlassBorder,
                    start = Offset(c.x + cos(angle) * inner, c.y + sin(angle) * inner),
                    end = Offset(c.x + cos(angle) * outer, c.y + sin(angle) * outer),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(PadColors.BgRaised, radius = r * 0.6f)
        }

        // 摇杆头：实色高对比，不玻璃化；边缘 1px 内描边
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
                drawCircle(PadColors.ControlPressed, radius = r * 0.94f, center = c)
                drawCircle(
                    color = PadColors.GlassBorder,
                    radius = r * 0.94f,
                    center = c,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = PadSpace.Stroke.toPx(),
                        cap = StrokeCap.Round
                    )
                )
                drawCircle(PadColors.BgDeep, radius = r * 0.5f, center = c)
            }
        }
    }
}
