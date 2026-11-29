package com.keralatv.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

object AppColors {
    val Background = Color(0xFF0B0F14)
    val Surface = Color(0xFF18212B)
    val SurfaceFocused = Color(0xFF27384A)
    val Accent = Color(0xFFFFD54A)
    val Text = Color(0xFFFFFFFF)
    val Muted = Color(0xFFC6D0DA)
    val Outline = Color(0xFF44525F)
    val Danger = Color(0xFFFF9A8A)
}

/** A quiet red-to-blue wash. Dark enough that the yellow focus ring stays unmistakable. */
object AppGradients {
    val Screen: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF3B1119), Color(0xFF101C34)),
        start = Offset.Zero,
        end = Offset.Infinite,
    )
}

@Composable
fun AppTheme(bigText: Boolean, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    // One setting makes everything easier to see: text, logos and buttons all grow together.
    val effectiveDensity = if (bigText) {
        Density(density.density * 1.15f, density.fontScale * 1.15f)
    } else {
        density
    }

    CompositionLocalProvider(LocalDensity provides effectiveDensity) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = AppColors.Accent,
                onPrimary = AppColors.Background,
                background = AppColors.Background,
                onBackground = AppColors.Text,
                surface = AppColors.Surface,
                onSurface = AppColors.Text,
                error = AppColors.Danger,
            ),
            typography = Typography(
                bodyLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Normal),
            ),
            content = content,
        )
    }
}
