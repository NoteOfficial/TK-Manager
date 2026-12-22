package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.AnimationMode
import com.example.data.ThemeMode

enum class TaskVisualState {
    IDLE, RUNNING, WARNING_FAIL, SUCCESS
}

@Immutable
data class NeonThemeExtras(
    val themeMode: ThemeMode,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val successGlow: Color,
    val warningGlow: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val highlightIntensity: Float,
    val uiScale: Float,
    val animationSmoothness: Float,
    val animationMode: AnimationMode
) {
    fun glowForState(state: TaskVisualState): Color = when (state) {
        TaskVisualState.IDLE -> primaryGlow
        TaskVisualState.RUNNING -> secondaryGlow
        TaskVisualState.WARNING_FAIL -> warningGlow
        TaskVisualState.SUCCESS -> successGlow
    }
}

val LocalNeonExtras = staticCompositionLocalOf {
    NeonThemeExtras(
        themeMode = ThemeMode.DARK,
        isDark = true,
        background = DarkBg,
        surface = DarkSurface,
        surfaceElevated = DarkSurfaceElevated,
        primaryGlow = DarkPrimary,
        secondaryGlow = DarkSecondary,
        successGlow = StateSuccessGlow,
        warningGlow = StateWarningFailGlow,
        border = DarkBorder,
        textPrimary = DarkText,
        textMuted = DarkMuted,
        highlightIntensity = 0.78f,
        uiScale = 1.0f,
        animationSmoothness = 1.0f,
        animationMode = AnimationMode.FULL
    )
}

@Composable
fun ApkSplitTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    highlightIntensity: Float = 0.78f,
    uiScale: Float = 1.0f,
    animationSmoothness: Float = 1.0f,
    animationMode: AnimationMode = AnimationMode.FULL,
    content: @Composable () -> Unit
) {
    val extras = when (themeMode) {
        ThemeMode.DARK -> NeonThemeExtras(
            themeMode = themeMode,
            isDark = true,
            background = DarkBg,
            surface = DarkSurface,
            surfaceElevated = DarkSurfaceElevated,
            primaryGlow = DarkPrimary,
            secondaryGlow = DarkSecondary,
            successGlow = DarkTertiary,
            warningGlow = StateWarningFailGlow,
            border = DarkBorder,
            textPrimary = DarkText,
            textMuted = DarkMuted,
            highlightIntensity = highlightIntensity,
            uiScale = uiScale,
            animationSmoothness = animationSmoothness,
            animationMode = animationMode
        )
        ThemeMode.LIGHT -> NeonThemeExtras(
            themeMode = themeMode,
            isDark = false,
            background = LightBg,
            surface = LightSurface,
            surfaceElevated = LightSurfaceElevated,
            primaryGlow = LightPrimary,
            secondaryGlow = LightSecondary,
            successGlow = LightTertiary,
            warningGlow = Color(0xFFD32F2F),
            border = LightBorder,
            textPrimary = LightText,
            textMuted = LightMuted,
            highlightIntensity = highlightIntensity,
            uiScale = uiScale,
            animationSmoothness = animationSmoothness,
            animationMode = animationMode
        )
        ThemeMode.BLUE -> NeonThemeExtras(
            themeMode = themeMode,
            isDark = true,
            background = BlueBg,
            surface = BlueSurface,
            surfaceElevated = BlueSurfaceElevated,
            primaryGlow = BluePrimary,
            secondaryGlow = BlueSecondary,
            successGlow = BlueTertiary,
            warningGlow = StateWarningFailGlow,
            border = BlueBorder,
            textPrimary = BlueText,
            textMuted = BlueMuted,
            highlightIntensity = highlightIntensity,
            uiScale = uiScale,
            animationSmoothness = animationSmoothness,
            animationMode = animationMode
        )
        ThemeMode.GOLDEN -> NeonThemeExtras(
            themeMode = themeMode,
            isDark = true,
            background = GoldBg,
            surface = GoldSurface,
            surfaceElevated = GoldSurfaceElevated,
            primaryGlow = GoldPrimary,
            secondaryGlow = GoldSecondary,
            successGlow = GoldTertiary,
            warningGlow = StateWarningFailGlow,
            border = GoldBorder,
            textPrimary = GoldText,
            textMuted = GoldMuted,
            highlightIntensity = highlightIntensity,
            uiScale = uiScale,
            animationSmoothness = animationSmoothness,
            animationMode = animationMode
        )
    }

    val colorScheme = if (extras.isDark) {
        darkColorScheme(
            primary = extras.primaryGlow,
            onPrimary = extras.background,
            secondary = extras.secondaryGlow,
            onSecondary = extras.background,
            tertiary = extras.successGlow,
            background = extras.background,
            onBackground = extras.textPrimary,
            surface = extras.surface,
            onSurface = extras.textPrimary,
            surfaceVariant = extras.surfaceElevated,
            onSurfaceVariant = extras.textMuted,
            outline = extras.border,
            error = extras.warningGlow
        )
    } else {
        lightColorScheme(
            primary = extras.primaryGlow,
            onPrimary = Color.White,
            secondary = extras.secondaryGlow,
            onSecondary = Color.White,
            tertiary = extras.successGlow,
            background = extras.background,
            onBackground = extras.textPrimary,
            surface = extras.surface,
            onSurface = extras.textPrimary,
            surfaceVariant = extras.surfaceElevated,
            onSurfaceVariant = extras.textMuted,
            outline = extras.border,
            error = extras.warningGlow
        )
    }

    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val ctx = view.context
            val activity = ctx as? android.app.Activity
            activity?.window?.let { window ->
                val bgArgb = android.graphics.Color.argb(
                    (extras.background.alpha * 255).toInt(),
                    (extras.background.red * 255).toInt(),
                    (extras.background.green * 255).toInt(),
                    (extras.background.blue * 255).toInt()
                )
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bgArgb))
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !extras.isDark
                controller.isAppearanceLightNavigationBars = !extras.isDark
            }
        }
    }

    CompositionLocalProvider(LocalNeonExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
