package com.ios26.safari.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = SafariBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7EAFF),
    onPrimaryContainer = Color(0xFF001E3C),
    secondary = SafariIndigo,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5E0FF),
    onSecondaryContainer = Color(0xFF1B0064),
    tertiary = SafariTeal,
    onTertiary = Color.White,
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF1C1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFE9E9EE),
    onSurfaceVariant = Color(0xFF636366),
    outline = Color(0xFFC7C7CC),
    error = SafariRed,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = SafariBlueDark,
    onPrimary = Color(0xFF00315C),
    primaryContainer = Color(0xFF004A8F),
    onPrimaryContainer = Color(0xFFD7EAFF),
    secondary = Color(0xFFBAB8FF),
    onSecondary = Color(0xFF2E0080),
    secondaryContainer = Color(0xFF4039A8),
    onSecondaryContainer = Color(0xFFE5E0FF),
    tertiary = Color(0xFF67D5E8),
    onTertiary = Color(0xFF00363F),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    outline = Color(0xFF545458),
    error = Color(0xFFFF6961),
    onError = Color(0xFF3D0000),
)

/**
 * 全 App 唯一主题入口。
 * - 深浅色默认跟随系统（[isSystemInDarkTheme]）。
 * - dynamicColor 可选：Android 12+ 使用系统动态取色（Material You）；默认关闭以贴近 Safari 品牌蓝。
 * - 状态栏图标明暗随主题切换。
 */
@Composable
fun SafariTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        shapes = Shapes(),
        content = content,
    )
}
