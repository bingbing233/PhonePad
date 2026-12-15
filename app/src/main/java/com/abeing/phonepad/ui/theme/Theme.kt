package com.abeing.phonepad.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * 翠影玻璃主题：固定深色，关闭 dynamicColor（G1）。
 * 状态栏与导航栏图标保持浅色，配合 MainActivity 的 enableEdgeToEdge()。
 */
private val PhonePadColorScheme = darkColorScheme(
    primary = PadColors.Brand,
    onPrimary = PadColors.OnBrand,
    secondary = PadColors.BrandDeep,
    onSecondary = PadColors.OnBrand,
    tertiary = PadColors.BrandLite,
    onTertiary = PadColors.OnBrand,
    background = PadColors.BgBase,
    onBackground = PadColors.TextPrimary,
    surface = PadColors.BgRaised,
    onSurface = PadColors.TextPrimary,
    error = PadColors.Danger,
    onError = PadColors.OnBrand
)

@Composable
fun PhonePadTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }
    MaterialTheme(
        colorScheme = PhonePadColorScheme,
        typography = Typography,
        content = content
    )
}
