package com.abeing.phonepad.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 字阶 28 / 22 / 16 / 14 / 12 / 11 sp，字重 400 / 600 / 800，对应 DESIGN-SPEC.md §5.4。 */
object PadFont {
    val Display = 28.sp
    val H1 = 22.sp
    val H2 = 16.sp
    val Body = 14.sp
    val Caption = 12.sp
    val Micro = 11.sp
}

private fun style(size: androidx.compose.ui.unit.TextUnit, weight: FontWeight) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size,
    lineHeight = size * 1.45f
)

val Typography = Typography(
    displayLarge = style(PadFont.Display, FontWeight.Bold).copy(lineHeight = PadFont.Display * 1.2f),
    headlineLarge = style(PadFont.H1, FontWeight.SemiBold).copy(lineHeight = PadFont.H1 * 1.2f),
    titleLarge = style(PadFont.H2, FontWeight.SemiBold),
    bodyLarge = style(PadFont.Body, FontWeight.Normal),
    bodyMedium = style(PadFont.Caption, FontWeight.Normal),
    labelLarge = style(PadFont.Caption, FontWeight.SemiBold),
    labelSmall = style(PadFont.Micro, FontWeight.Normal)
)
