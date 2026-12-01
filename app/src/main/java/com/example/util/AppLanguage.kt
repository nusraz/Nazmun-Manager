package com.example.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val regionCurrencyLabel: String,
    val currencySymbol: String,
    val pdfCurrencyCode: String,
    val locale: Locale,
) {
    ENGLISH_BD(
        code = "en_bd",
        nativeName = "English (BD)",
        regionCurrencyLabel = "Bangladesh • ৳ BDT",
        currencySymbol = "৳",
        pdfCurrencyCode = "BDT",
        locale = Locale.US
    ),
    ENGLISH_US(
        code = "en_us",
        nativeName = "English (US / Global)",
        regionCurrencyLabel = "United States • $ USD",
        currencySymbol = "$",
        pdfCurrencyCode = "USD",
        locale = Locale.US
    ),
    ENGLISH_GB(
        code = "en_gb",
        nativeName = "English (UK)",
        regionCurrencyLabel = "United Kingdom • £ GBP",
        currencySymbol = "£",
        pdfCurrencyCode = "GBP",
        locale = Locale.UK
    ),
    BANGLA(
        code = "bn",
        nativeName = "বাংলা",
        regionCurrencyLabel = "বাংলাদেশ • ৳ BDT",
        currencySymbol = "৳",
        pdfCurrencyCode = "BDT",
        locale = Locale.forLanguageTag("bn-BD")
    ),
    HINDI(
        code = "hi",
        nativeName = "हिन्दी",
        regionCurrencyLabel = "भारत • ₹ INR",
        currencySymbol = "₹",
        pdfCurrencyCode = "INR",
        locale = Locale.forLanguageTag("hi-IN")
    ),
    ARABIC(
        code = "ar",
        nativeName = "العربية",
        regionCurrencyLabel = "السعودية • SAR",
        currencySymbol = "SAR",
        pdfCurrencyCode = "SAR",
        locale = Locale.forLanguageTag("ar-SA")
    ),
    SPANISH(
        code = "es",
        nativeName = "Español",
        regionCurrencyLabel = "España / UE • € EUR",
        currencySymbol = "€",
        pdfCurrencyCode = "EUR",
        locale = Locale.forLanguageTag("es-ES")
    ),
    FRENCH(
        code = "fr",
        nativeName = "Français",
        regionCurrencyLabel = "France / UE • € EUR",
        currencySymbol = "€",
        pdfCurrencyCode = "EUR",
        locale = Locale.FRANCE
    ),
    PORTUGUESE(
        code = "pt",
        nativeName = "Português",
        regionCurrencyLabel = "Brasil • R$ BRL",
        currencySymbol = "R$",
        pdfCurrencyCode = "BRL",
        locale = Locale.forLanguageTag("pt-BR")
    ),
    INDONESIAN(
        code = "id",
        nativeName = "Bahasa Indonesia",
        regionCurrencyLabel = "Indonesia • Rp IDR",
        currencySymbol = "Rp",
        pdfCurrencyCode = "IDR",
        locale = Locale.forLanguageTag("id-ID")
    ),
    TURKISH(
        code = "tr",
        nativeName = "Türkçe",
        regionCurrencyLabel = "Türkiye • ₺ TRY",
        currencySymbol = "₺",
        pdfCurrencyCode = "TRY",
        locale = Locale.forLanguageTag("tr-TR")
    ),
    JAPANESE(
        code = "ja",
        nativeName = "日本語",
        regionCurrencyLabel = "日本 • ¥ JPY",
        currencySymbol = "¥",
        pdfCurrencyCode = "JPY",
        locale = Locale.JAPAN
    );

    companion object {
        fun fromCode(code: String?): AppLanguage {
            if (code.isNullOrBlank()) return ENGLISH_BD
            return entries.firstOrNull { it.code == code } ?: ENGLISH_BD
        }
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH_BD }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }

@Composable
@ReadOnlyComposable
fun rememberAppStrings(): AppStrings = LocalAppStrings.current
