package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Editorial Emerald & Warm Sand Finance Palette
val EmeraldPrimary = Color(0xFF0B6E4F)
val EmeraldDeep = Color(0xFF074D37)
val EmeraldLight = Color(0xFFD7F3E7)
val EmeraldOnLight = Color(0xFF053827)

val SaffronSecondary = Color(0xFFD97706)
val SaffronSoft = Color(0xFFFEF3C7)
val SaffronOnSoft = Color(0xFF78350F)

val SlateIndigoTertiary = Color(0xFF2E5A88)
val SlateIndigoSoft = Color(0xFFE0ECF8)
val SlateIndigoOnSoft = Color(0xFF173657)

val IncomeGreen = Color(0xFF0B875B)
val IncomeGreenBg = Color(0xFFE6F6EF)
val ExpenseCoral = Color(0xFFC83E3B)
val ExpenseCoralBg = Color(0xFFFDECEC)
val BajarAmber = Color(0xFFC26A0A)
val BajarAmberBg = Color(0xFFFEF3E2)
val MealTeal = Color(0xFF0E7490)
val MealTealBg = Color(0xFFE0F4F8)

// Light Surface Tokens
val WarmCreamBg = Color(0xFFF7F6F2)
val CardWhite = Color(0xFFFFFFFF)
val SoftStoneVariant = Color(0xFFEEECE5)
val OutlineStone = Color(0xFFDAD6CA)
val TextInk = Color(0xFF171A18)
val TextMuted = Color(0xFF5D635F)

// Dark Surface Tokens
val ObsidianBg = Color(0xFF0F1413)
val DarkCardSurface = Color(0xFF18201E)
val DarkSurfaceVariant = Color(0xFF222D2A)
val DarkOutline = Color(0xFF313F3B)
val DarkInk = Color(0xFFF1F4F2)
val DarkMuted = Color(0xFFA6B2AC)
val DarkEmeraldPrimary = Color(0xFF4CD6A4)
val DarkEmeraldContainer = Color(0xFF0B4E38)
val DarkSaffron = Color(0xFFF5B041)
val DarkSaffronContainer = Color(0xFF5A3706)
val DarkIndigo = Color(0xFF7CB2EA)
val DarkIndigoContainer = Color(0xFF1C3B5C)
val DarkErrorRed = Color(0xFFF28B82)
val DarkErrorContainer = Color(0xFF5E1D1B)

// Bank Card Accent Colors
fun bankAccentColors(key: String): Pair<Color, Color> = when (key) {
    "INDIGO" -> Color(0xFF284B7A) to Color(0xFF3E6BA3)
    "AMBER" -> Color(0xFFB45309) to Color(0xFFD97706)
    "TEAL" -> Color(0xFF0F766E) to Color(0xFF149187)
    "CRIMSON" -> Color(0xFF9F2B2B) to Color(0xFFC84343)
    "SLATE" -> Color(0xFF334155) to Color(0xFF475569)
    else -> Color(0xFF0B6E4F) to Color(0xFF12946B) // EMERALD
}

fun adaptiveBadgeBg(lightBg: Color, accent: Color, isDark: Boolean): Color =
    if (isDark) accent.copy(alpha = 0.20f) else lightBg

fun adaptiveIncomeColor(isDark: Boolean): Color = if (isDark) DarkEmeraldPrimary else IncomeGreen
fun adaptiveExpenseColor(isDark: Boolean): Color = if (isDark) DarkErrorRed else ExpenseCoral
fun adaptiveBajarColor(isDark: Boolean): Color = if (isDark) DarkSaffron else BajarAmber
fun adaptiveMealColor(isDark: Boolean): Color = if (isDark) Color(0xFF56C2DF) else MealTeal

