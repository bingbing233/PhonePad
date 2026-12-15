package com.abeing.phonepad.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * 翠影玻璃 v2 绿色主题色板，对应 DESIGN-SPEC.md §5.2。
 * 所有色值对底色 #0B1A14 已按 WCAG AA 校验（正文 16.90:1，最低 BrandDeep 4.79:1）。
 *
 * 两条硬约束：
 *  1. 品牌渐变上必须用 OnBrand 深字，白字仅 1.81:1 不达标。
 *  2. 主题渐变不进入状态胶囊；状态语义色靠明度分层与位置分离。
 */
object PadColors {
    val BgBase = Color(0xFF0B1A14)
    val BgRaised = Color(0xFF10261C)
    val BgDeep = Color(0xFF16382A)

    /** rgba(255,255,255,0.07) / rgba(255,255,255,0.16)，仅用于非交互承载层。 */
    val GlassFill = Color(0x12FFFFFF)
    val GlassBorder = Color(0x29FFFFFF)

    val ControlSolid = Color(0xFF21463A)
    val ControlPressed = Color(0xFF2E5E4A)

    val TextPrimary = Color(0xFFF0FBF4)
    val TextSecondary = Color(0xFFB7DBC8)

    val BrandLite = Color(0xFF86EFAC)
    val Brand = Color(0xFF34D399)
    val BrandDeep = Color(0xFF0D9488)
    val OnBrand = Color(0xFF0B1A14)

    val Success = Color(0xFF6EE7A8)
    val Warning = Color(0xFFF0C674)
    val Danger = Color(0xFFFB7185)
    val Idle = Color(0xFF8FB3A2)

    val KeyY = Color(0xFFF0C674)
    val KeyX = Color(0xFF67B8E8)
    val KeyB = Color(0xFFFB7185)
    val KeyA = Color(0xFFA7F3D0)
}

/** 页面底：墨绿夜幕三段渐变，禁止纯黑与外发光。 */
val PadBackgroundBrush: Brush = Brush.linearGradient(
    listOf(PadColors.BgBase, PadColors.BgRaised, PadColors.BgDeep)
)

/** 品牌渐变：只出现在容器、当前态、主 CTA；文字必须配 PadColors.OnBrand。 */
val PadBrandBrush: Brush = Brush.linearGradient(
    listOf(PadColors.BrandLite, PadColors.Brand, PadColors.BrandDeep)
)
