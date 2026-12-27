package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val TeamQuizColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = InkOnAccent,
    primaryContainer = ElectricCyanSoft,
    onPrimaryContainer = ElectricCyan,
    secondary = ElectricViolet,
    onSecondary = TextPrimary,
    secondaryContainer = ElectricVioletSoft,
    onSecondaryContainer = TextPrimary,
    tertiary = WarmGold,
    onTertiary = InkOnAccent,
    tertiaryContainer = WarmGoldSoft,
    onTertiaryContainer = WarmGold,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = GlassSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = GlassBorderBright,
    error = CoralDanger,
    onError = TextPrimary,
    errorContainer = CoralSoft,
    onErrorContainer = CoralDanger
)

val TeamQuizShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun TeamQuizTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = TeamQuizColorScheme,
        typography = Typography,
        shapes = TeamQuizShapes,
        content = content
    )
}
