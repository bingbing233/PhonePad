package com.abeing.phonepad.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * 几何 token，对应 DESIGN-SPEC.md §5.4。
 * 圆角 14 / 20 / 26 / 999 dp，图形级局部造型 2 / 6 dp。
 * Pill 在实现上用 50% 半径，等价于规格中的 999 dp（超出短边一半自动收敛为胶囊）。
 */
object PadRadius {
    val Control = 14.dp
    val Card = 20.dp
    val Surface = 26.dp
    val Pill = 999.dp
    val Graphic = 6.dp
    val GraphicTiny = 2.dp
    val Stroke = 1.dp
}

object PadShapes {
    val Control = RoundedCornerShape(PadRadius.Control)
    val Card = RoundedCornerShape(PadRadius.Card)
    val Surface = RoundedCornerShape(PadRadius.Surface)
    val Pill = RoundedCornerShape(percent = 50)
    val Graphic = RoundedCornerShape(PadRadius.Graphic)
    val GraphicTiny = RoundedCornerShape(PadRadius.GraphicTiny)
}
