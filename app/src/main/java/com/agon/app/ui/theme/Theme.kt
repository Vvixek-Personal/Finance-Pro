package com.agon.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agon.app.R

private val inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)
val modernFontFamily get() = when (activeFontFamilyChoiceState) {
    "Classic Serif" -> FontFamily.Serif
    "Tech Monospace" -> FontFamily.Monospace
    "Sans Serif" -> FontFamily.SansSerif
    else -> inter
}
private fun type(family: FontFamily): Typography {
    fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, space: Double = -.2) = TextStyle(
        fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = space.sp
    )
    return Typography(
        displayLarge = text(42,49,FontWeight.Bold,-1.6), displayMedium = text(36,42,FontWeight.Bold,-1.3),
        displaySmall = text(32,38,FontWeight.Bold,-1.1), headlineLarge = text(30,37,FontWeight.Bold,-.95),
        headlineMedium = text(25,31,FontWeight.Bold,-.8), headlineSmall = text(21,27,FontWeight.Bold,-.62),
        titleLarge = text(19,24,FontWeight.Bold,-.48), titleMedium = text(16,21,FontWeight.SemiBold,-.36),
        titleSmall = text(14,19,FontWeight.SemiBold,-.24), bodyLarge = text(16,22), bodyMedium = text(14,20),
        bodySmall = text(12,17,space=-.06), labelLarge = text(15,20,FontWeight.SemiBold,-.25),
        labelMedium = text(13,17,FontWeight.Medium,-.14), labelSmall = text(11,14,FontWeight.Medium,-.05)
    )
}
@Composable
fun FinancerTheme(dark: Boolean, content: @Composable () -> Unit) {
    isDarkModeActive = dark
    val palette = remember(dark, SleekPrimary, isHighContrastActive) {
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = SleekPrimary, onPrimary = onAccentColor,
            primaryContainer = SleekPrimaryContainer, onPrimaryContainer = SleekPrimary,
            secondary = SleekPrimary, onSecondary = onAccentColor,
            secondaryContainer = SleekPrimaryContainer, onSecondaryContainer = SleekPrimary,
            tertiary = IncomeGreen, background = SleekBg, onBackground = SleekTextPrimary,
            surface = SleekSurface, surfaceBright = SleekSurface, onSurface = SleekTextPrimary,
            surfaceVariant = SleekInputBg, onSurfaceVariant = SleekTextSecondary,
            surfaceContainer = SleekInputBg, surfaceContainerLow = SleekBg,
            surfaceContainerHigh = SleekSurface, surfaceContainerHighest = SleekInputBg,
            outline = SleekTextSecondary, outlineVariant = SleekBorder,
            surfaceTint = Color.Transparent, error = ExpenseRed, onError = Color.White,
            inverseSurface = SleekTextPrimary, inverseOnSurface = SleekSurface, inversePrimary = SleekPrimary
        )
    }
    val family = modernFontFamily
    MaterialTheme(
        colorScheme = palette, typography = remember(family) { type(family) },
        shapes = Shapes(RoundedCornerShape(8.dp), RoundedCornerShape(13.dp), RoundedCornerShape(17.dp), RoundedCornerShape(23.dp), RoundedCornerShape(30.dp)),
        content = { CompositionLocalProvider(LocalContentColor provides palette.onSurface, content = content) }
    )
}
