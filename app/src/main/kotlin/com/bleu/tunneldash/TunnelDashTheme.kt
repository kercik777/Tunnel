package com.bleu.tunneldash

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    System("System"),
    Light("Light"),
    Dark("Dark")
}

data class AccentOption(val name: String, val color: Color)

val AccentOptions = listOf(
    AccentOption("Violet", Color(0xFF6C5CE7)),
    AccentOption("Blue", Color(0xFF2F6BFF)),
    AccentOption("Teal", Color(0xFF00A99D)),
    AccentOption("Orange", Color(0xFFFF7043)),
    AccentOption("Pink", Color(0xFFE84393)),
    AccentOption("Green", Color(0xFF2EAD5B)),
    AccentOption("Neon", Color(0xFFFF2E93))
)

private fun onColorFor(c: Color) = if (c.luminance() > 0.5f) Color(0xFF101018) else Color.White

private fun darkScheme(accent: Color): ColorScheme {
    val primary = lerp(accent, Color.White, 0.3f)
    return darkColorScheme(
        primary = primary,
        onPrimary = onColorFor(primary),
        primaryContainer = lerp(Color(0xFF181C29), accent, 0.45f),
        onPrimaryContainer = Color.White,
        secondary = lerp(accent, Color.White, 0.5f),
        secondaryContainer = lerp(Color(0xFF212636), accent, 0.28f),
        onSecondaryContainer = Color(0xFFEDEEF6),
        background = Color(0xFF0D1017),
        onBackground = Color(0xFFE6E8F2),
        surface = Color(0xFF0D1017),
        onSurface = Color(0xFFE6E8F2),
        surfaceVariant = Color(0xFF232838),
        onSurfaceVariant = Color(0xFFB5BBCE),
        surfaceContainerLow = Color(0xFF131722),
        surfaceContainer = Color(0xFF181C29),
        surfaceContainerHigh = Color(0xFF212636),
        surfaceContainerHighest = Color(0xFF2A3042),
        outline = Color(0xFF7D839A),
        outlineVariant = Color(0xFF30364A)
    )
}

private fun lightScheme(accent: Color): ColorScheme {
    val primary = lerp(accent, Color.Black, 0.1f)
    return lightColorScheme(
        primary = primary,
        onPrimary = onColorFor(primary),
        primaryContainer = lerp(Color(0xFFEEF0F9), accent, 0.25f),
        onPrimaryContainer = Color(0xFF14161F),
        secondary = lerp(accent, Color.Black, 0.2f),
        secondaryContainer = lerp(Color(0xFFE6E9F5), accent, 0.2f),
        onSecondaryContainer = Color(0xFF14161F),
        background = Color(0xFFF6F7FC),
        onBackground = Color(0xFF14161F),
        surface = Color(0xFFF6F7FC),
        onSurface = Color(0xFF14161F),
        surfaceVariant = Color(0xFFE2E4F0),
        onSurfaceVariant = Color(0xFF454A5C),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFEEF0F9),
        surfaceContainerHigh = Color(0xFFE6E9F5),
        surfaceContainerHighest = Color(0xFFDDE1F0),
        outline = Color(0xFF767B90),
        outlineVariant = Color(0xFFC9CDDF)
    )
}

/**
 * Follows the phone's light/dark setting (or the user's override), tinted by the chosen accent.
 * With [dynamicColor] on (Android 12+) the colors come from the phone's wallpaper instead.
 */
@Composable
fun TunnelDashTheme(
    themeMode: ThemeMode,
    accent: Color,
    dynamicColor: Boolean,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkScheme(accent)
        else -> lightScheme(accent)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findHostActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialTheme(colorScheme = scheme, content = content)
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
