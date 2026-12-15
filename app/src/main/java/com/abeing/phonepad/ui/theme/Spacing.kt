package com.abeing.phonepad.ui.theme

import androidx.compose.ui.unit.dp

/** 8pt 栅格间距与硬约束尺寸，对应 DESIGN-SPEC.md §5.4 / §7。 */
object PadSpace {
    val S1 = 4.dp
    val S2 = 8.dp
    val S3 = 12.dp
    val S4 = 16.dp
    val S5 = 24.dp
    val S6 = 32.dp
    val S7 = 48.dp

    /** 可点控件触控区下限。 */
    val TouchMin = 56.dp

    /** 5 屏统一顶栏高度。 */
    val TopBar = 56.dp

    /** 相邻可点控件净间距下限。 */
    val ControlGap = 8.dp

    /** 1dp 细描边。 */
    val Stroke = 1.dp
}
