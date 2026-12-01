package com.example.ui.theme

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.ui.components.InstantPressIndication
import com.example.util.AppLanguage
import com.example.util.DateUtils
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.LocalIsDarkTheme
import com.example.util.appStringsFor

val LocalAppTextMeasurer = staticCompositionLocalOf<TextMeasurer?> { null }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldLight,
    onPrimaryContainer = EmeraldOnLight,
    secondary = SaffronSecondary,
    onSecondary = Color.White,
    secondaryContainer = SaffronSoft,
    onSecondaryContainer = SaffronOnSoft,
    tertiary = SlateIndigoTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SlateIndigoSoft,
    onTertiaryContainer = SlateIndigoOnSoft,
    background = WarmCreamBg,
    onBackground = TextInk,
    surface = CardWhite,
    onSurface = TextInk,
    surfaceVariant = SoftStoneVariant,
    onSurfaceVariant = TextMuted,
    outline = OutlineStone,
    outlineVariant = Color(0xFFE7E4DA),
    error = ExpenseCoral,
    onError = Color.White,
    errorContainer = ExpenseCoralBg,
    onErrorContainer = Color(0xFF6B1A18)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color(0xFF04291C),
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = EmeraldLight,
    secondary = DarkSaffron,
    onSecondary = Color(0xFF331D02),
    secondaryContainer = DarkSaffronContainer,
    onSecondaryContainer = SaffronSoft,
    tertiary = DarkIndigo,
    onTertiary = Color(0xFF0D233A),
    tertiaryContainer = DarkIndigoContainer,
    onTertiaryContainer = SlateIndigoSoft,
    background = ObsidianBg,
    onBackground = DarkInk,
    surface = DarkCardSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF26322E),
    error = DarkErrorRed,
    onError = Color(0xFF3D0C0A),
    errorContainer = DarkErrorContainer,
    onErrorContainer = Color(0xFFFADBD9)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HisabKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    language: AppLanguage = AppLanguage.ENGLISH_BD,
    content: @Composable () -> Unit,
) {
    DateUtils.applyLanguageConfig(language)
    val strings = remember(language) { appStringsFor(language) }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val sharedTextMeasurer = rememberTextMeasurer(cacheSize = 128)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes
    ) {
        CompositionLocalProvider(
            LocalIndication provides InstantPressIndication,
            LocalRippleConfiguration provides null,
            LocalOverscrollConfiguration provides null,
            LocalAppTextMeasurer provides sharedTextMeasurer,
            LocalIsDarkTheme provides darkTheme,
            LocalAppLanguage provides language,
            LocalAppStrings provides strings,
            content = content
        )
    }
}
