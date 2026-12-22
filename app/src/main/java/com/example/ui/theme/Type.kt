package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Register only FontWeight.Normal per static TTF so Compose FontSynthesis.All
// renders crisp bold strokes consistently across all devices regardless of OEM system fonts.
val RobotoFontFamily = FontFamily(Font(R.font.roboto, FontWeight.Normal))

// 5 English Google Fonts (Premium Custom Fonts)
val PoppinsFontFamily = FontFamily(Font(R.font.poppins, FontWeight.Normal))
val MontserratFontFamily = FontFamily(Font(R.font.montserrat, FontWeight.Normal))
val OutfitFontFamily = FontFamily(Font(R.font.outfit, FontWeight.Normal))
val PlayfairDisplayFontFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
val LoraFontFamily = FontFamily(Font(R.font.lora, FontWeight.Normal))

// 5 Bangla Google Fonts (Premium Custom Fonts)
val HindSiliguriFontFamily = FontFamily(Font(R.font.hind_siliguri, FontWeight.Normal))
val NotoSansBengaliFontFamily = FontFamily(Font(R.font.noto_sans_bengali, FontWeight.Normal))
val NotoSerifBengaliFontFamily = FontFamily(Font(R.font.noto_serif_bengali, FontWeight.Normal))
val BalooDa2FontFamily = FontFamily(Font(R.font.baloo_da_2, FontWeight.Normal))
val AtmaFontFamily = FontFamily(Font(R.font.atma, FontWeight.Normal))

// Default aliases kept for backward compatibility; all default UI uses Roboto.
val SpaceGroteskFontFamily = RobotoFontFamily
val PlusJakartaFontFamily = RobotoFontFamily
val JetBrainsMonoFontFamily = RobotoFontFamily

val LocalFleearnFontFamily = staticCompositionLocalOf { RobotoFontFamily }

enum class AppFontOption(
    val key: String,
    val label: String,
    val category: String,
    val sampleText: String,
    val premiumOnly: Boolean,
    val fontFamily: FontFamily
) {
    ROBOTO("Roboto", "Roboto (Default)", "DEFAULT", "Aa অ আ", false, RobotoFontFamily),
    POPPINS("Poppins", "Poppins", "ENGLISH", "Aa Bb 123", true, PoppinsFontFamily),
    MONTSERRAT("Montserrat", "Montserrat", "ENGLISH", "Aa Bb 123", true, MontserratFontFamily),
    OUTFIT("Outfit", "Outfit", "ENGLISH", "Aa Bb 123", true, OutfitFontFamily),
    PLAYFAIR_DISPLAY("Playfair Display", "Playfair Display", "ENGLISH", "Aa Bb 123", true, PlayfairDisplayFontFamily),
    LORA("Lora", "Lora", "ENGLISH", "Aa Bb 123", true, LoraFontFamily),
    HIND_SILIGURI("Hind Siliguri", "Hind Siliguri", "BANGLA", "অ আ ক খ", true, HindSiliguriFontFamily),
    NOTO_SANS_BENGALI("Noto Sans Bengali", "Noto Sans Bengali", "BANGLA", "অ আ ক খ", true, NotoSansBengaliFontFamily),
    NOTO_SERIF_BENGALI("Noto Serif Bengali", "Noto Serif Bengali", "BANGLA", "অ আ ক খ", true, NotoSerifBengaliFontFamily),
    BALOO_DA_2("Baloo Da 2", "Baloo Da 2", "BANGLA", "অ আ ক খ", true, BalooDa2FontFamily),
    ATMA("Atma", "Atma", "BANGLA", "অ আ ক খ", true, AtmaFontFamily),
    DEVICE("Device", "Device Font", "SYSTEM", "Aa অ আ", true, FontFamily.Default);

    companion object {
        fun fromKey(key: String?): AppFontOption =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: ROBOTO
    }
}

fun buildFleearnTypography(fontFamily: FontFamily = RobotoFontFamily): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.25).sp
    ),
    displaySmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.5.sp,
        lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.5.sp,
        lineHeight = 23.sp
    ),
    titleMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.5.sp
    ),
    titleSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.5.sp
    ),
    bodySmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp
    ),
    labelMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.5.sp
    )
)

val FleearnTypography = buildFleearnTypography(RobotoFontFamily)
