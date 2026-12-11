package com.zaod.receipt.go.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ReceiptGoLightColorScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = SurfaceWhite,
    primaryContainer = SurfaceSubtle,
    onPrimaryContainer = InkPrimary,
    secondary = BrandTeal,
    onSecondary = SurfaceWhite,
    secondaryContainer = BrandTealSoft,
    onSecondaryContainer = BrandTealDark,
    tertiary = BrandBlue,
    onTertiary = SurfaceWhite,
    tertiaryContainer = BrandBlueSoft,
    onTertiaryContainer = InkPrimary,
    background = BgLight,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    outline = BorderHairline,
    outlineVariant = BorderHairline,
    error = StatusDanger,
    onError = SurfaceWhite,
    errorContainer = StatusDangerSoft,
    onErrorContainer = StatusDanger
)

val ReceiptGoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ReceiptGoTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = BgLight.toArgb()
                window.navigationBarColor = SurfaceWhite.toArgb()
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = true
                    isAppearanceLightNavigationBars = true
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = ReceiptGoLightColorScheme,
        typography = ReceiptGoTypography,
        shapes = ReceiptGoShapes,
        content = content
    )
}
