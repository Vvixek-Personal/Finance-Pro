package com.agon.app.ui.theme

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

var themeModeState by mutableStateOf("light")
var isDarkModeActive by mutableStateOf(false)
var isHighContrastActive by mutableStateOf(false)
var isFollowDeviceColorsState by mutableStateOf(false)
var activeFontFamilyChoiceState by mutableStateOf("Default")
private var accent by mutableStateOf(Color(0xFF315F9F))
fun updateThemeColors(index: Int, customHue: Float) {
    accent = getPresetThemeColors(index, customHue.coerceIn(0f,360f)).first
}
fun lighten(color: Color, amount: Float) = lerp(color, Color.White, amount)
fun mixPrimaryWithColor(primary: Color, base: Color, fraction: Float) = lerp(base, primary, fraction)
fun textColorFor(background: Color) = if (background.luminance() > .42f) Color(0xFF0D1423) else Color.White
val SleekPrimary get() = if (isDarkModeActive) lighten(accent, .44f) else accent
val onAccentColor get() = textColorFor(SleekPrimary)
val SleekBg get() = if (isDarkModeActive) Color(0xFF0F1115) else Color(0xFFF5F6F8)
val SleekSurface get() = if (isDarkModeActive) Color(0xFF1C2026) else Color.White
val SleekInputBg get() = if (isDarkModeActive) Color(0xFF2A2E36) else Color(0xFFF2F4F7)
val SleekPrimaryContainer get() = lerp(SleekSurface,SleekPrimary,if(isDarkModeActive) .23f else .11f)
val SleekTextPrimary get() = if (isDarkModeActive) Color(0xFFF8F9FE) else Color(0xFF10131D)
val SleekTextSecondary get() = when {
    isHighContrastActive -> if (isDarkModeActive) Color(0xFFDDDFEB) else Color(0xFF3B4050)
    isDarkModeActive -> Color(0xFFA6ABBA)
    else -> Color(0xFF616B79)
}
val SleekNeutralLight get() = if (isDarkModeActive) Color(0xFF373B48) else Color(0xFFE8EBF2)
val SleekBorder get() = if (isHighContrastActive) SleekTextSecondary else SleekNeutralLight
val IncomeGreen get() = if (isDarkModeActive) Color(0xFF79D5B3) else Color(0xFF167257)
val ExpenseRed get() = if (isDarkModeActive) Color(0xFFFF9397) else Color(0xFFBB3E4A)
val ExpenseRedBg get() = tintedChipBg(ExpenseRed)
val IncomeGreenBg get() = tintedChipBg(IncomeGreen)
val WarningOrange = Color(0xFFF18B25)
val SavingGold = Color(0xFFF5A524)
fun tintedChipBg(accent: Color) = accent.copy(alpha = if (isDarkModeActive) .21f else .10f)
fun tintedChipFg(accent: Color) = if (isDarkModeActive) lighten(accent, .30f) else accent
