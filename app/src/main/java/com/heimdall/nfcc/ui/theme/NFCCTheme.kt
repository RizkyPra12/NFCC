/**
 * Material 3 Expressive theme for NFCC (Sage light / Forest dark palettes, typography, and shapes).
 * Reactively observes [AppSettingsPrefs.themeMode] and [AppSettingsPrefs.fontScale] via `LocalDensity`.
 */
package com.heimdall.nfcc.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heimdall.nfcc.R
import com.heimdall.nfcc.core.AppSettingsPrefs

private val GoogleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private val NunitoFont = GoogleFont("Nunito")

/**
 * Rounded Google Font (`Nunito`) via Google Play Services downloadable fonts.
 * Compose automatically falls back to the platform sans-serif typeface if unavailable.
 */
val NFCCFontFamily: FontFamily = runCatching {
    FontFamily(
        Font(googleFont = NunitoFont, fontProvider = GoogleFontProvider, weight = FontWeight.Normal),
        Font(googleFont = NunitoFont, fontProvider = GoogleFontProvider, weight = FontWeight.Medium),
        Font(googleFont = NunitoFont, fontProvider = GoogleFontProvider, weight = FontWeight.SemiBold),
        Font(googleFont = NunitoFont, fontProvider = GoogleFontProvider, weight = FontWeight.Bold)
    )
}.getOrDefault(FontFamily.SansSerif)

private val SageLightPrimary = Color(0xFF2D6A4F)
private val SageLightOnPrimary = Color(0xFFFFFFFF)
private val SageLightPrimaryContainer = Color(0xFFC4EBD4)
private val SageLightOnPrimaryContainer = Color(0xFF0A2E1D)

private val SageLightSecondary = Color(0xFF4D6356)
private val SageLightOnSecondary = Color(0xFFFFFFFF)
private val SageLightSecondaryContainer = Color(0xFFD1E8D9)
private val SageLightOnSecondaryContainer = Color(0xFF102218)

private val SageLightTertiary = Color(0xFF396470) // Muted slate-teal for links/mentions
private val SageLightOnTertiary = Color(0xFFFFFFFF)
private val SageLightTertiaryContainer = Color(0xFFC0E8F4)
private val SageLightOnTertiaryContainer = Color(0xFF06232B)

private val SageLightError = Color(0xFFB3261E)
private val SageLightOnError = Color(0xFFFFFFFF)
private val SageLightErrorContainer = Color(0xFFF9DEDC)
private val SageLightOnErrorContainer = Color(0xFF410E0B)

private val SageLightBackground = Color(0xFFF5F8F5)
private val SageLightOnBackground = Color(0xFF181D19)
private val SageLightSurface = Color(0xFFF5F8F5)
private val SageLightOnSurface = Color(0xFF181D19)
private val SageLightSurfaceVariant = Color(0xFFDDE5DE)
private val SageLightOnSurfaceVariant = Color(0xFF424B44)

private val SageLightOutline = Color(0xFF727C74)
private val SageLightOutlineVariant = Color(0xFFC2CCC4)
private val SageLightScrim = Color(0xFF000000)

private val SageLightInverseSurface = Color(0xFF2C322D)
private val SageLightInverseOnSurface = Color(0xFFEDF2EE)
private val SageLightInversePrimary = Color(0xFF8FD4AF)

private val SageLightSurfaceDim = Color(0xFFD6DDD7)
private val SageLightSurfaceBright = Color(0xFFF5F8F5)
private val SageLightSurfaceContainerLowest = Color(0xFFFFFFFF)
private val SageLightSurfaceContainerLow = Color(0xFFEFF4F0)
private val SageLightSurfaceContainer = Color(0xFFE8EFEA)
private val SageLightSurfaceContainerHigh = Color(0xFFE2E9E3)
private val SageLightSurfaceContainerHighest = Color(0xFFDBE3DD)

private val SageDarkPrimary = Color(0xFF8FD4AF)
private val SageDarkOnPrimary = Color(0xFF083823)
private val SageDarkPrimaryContainer = Color(0xFF1C4F37)
private val SageDarkOnPrimaryContainer = Color(0xFFC9F2D9)

private val SageDarkSecondary = Color(0xFFB4CCB9)
private val SageDarkOnSecondary = Color(0xFF203528)
private val SageDarkSecondaryContainer = Color(0xFF364B3E)
private val SageDarkOnSecondaryContainer = Color(0xFFD0E8D6)

private val SageDarkTertiary = Color(0xFFA2CCD9)
private val SageDarkOnTertiary = Color(0xFF0B3440)
private val SageDarkTertiaryContainer = Color(0xFF234B57)
private val SageDarkOnTertiaryContainer = Color(0xFFBEE8F5)

private val SageDarkError = Color(0xFFF2B8B5)
private val SageDarkOnError = Color(0xFF601410)
private val SageDarkErrorContainer = Color(0xFF8C1D18)
private val SageDarkOnErrorContainer = Color(0xFFF9DEDC)

private val SageDarkBackground = Color(0xFF101411)
private val SageDarkOnBackground = Color(0xFFE1E7E2)
private val SageDarkSurface = Color(0xFF101411)
private val SageDarkOnSurface = Color(0xFFE1E7E2)
private val SageDarkSurfaceVariant = Color(0xFF404942)
private val SageDarkOnSurfaceVariant = Color(0xFFBFC9C1)

private val SageDarkOutline = Color(0xFF8A948C)
private val SageDarkOutlineVariant = Color(0xFF404942)
private val SageDarkScrim = Color(0xFF000000)

private val SageDarkInverseSurface = Color(0xFFE1E7E2)
private val SageDarkInverseOnSurface = Color(0xFF2C322D)
private val SageDarkInversePrimary = Color(0xFF2D6A4F)

private val SageDarkSurfaceDim = Color(0xFF101411)
private val SageDarkSurfaceBright = Color(0xFF363C37)
private val SageDarkSurfaceContainerLowest = Color(0xFF0B0F0C)
private val SageDarkSurfaceContainerLow = Color(0xFF171C18)
private val SageDarkSurfaceContainer = Color(0xFF1C221E)
private val SageDarkSurfaceContainerHigh = Color(0xFF262C28)
private val SageDarkSurfaceContainerHighest = Color(0xFF303732)

// Legacy aliases re-pointed to the new Sage & Deep Forest tokens
val NfccDarkBackground = SageDarkBackground
val NfccDarkSurface = SageDarkSurface
val NfccDarkCard = SageDarkSurfaceContainer
val NfccDarkBottomBar = SageDarkSurfaceContainerLow
val NfccDarkSurfaceHigh = SageDarkSurfaceContainerHigh
val NfccDarkNavIndicator = SageDarkPrimaryContainer
val NfccDarkPrimary = SageDarkPrimary
val NfccDarkPrimaryAccent = SageDarkPrimary
val NfccButtonOlive = SageLightSecondary

val NfccLightBackground = SageLightBackground
val NfccLightSurface = SageLightSurface
val NfccLightCard = SageLightSurfaceContainer
val NfccLightSurfaceHigh = SageLightSurfaceContainerHigh
val NfccLightNavIndicator = SageLightPrimaryContainer
val NfccLightPrimary = SageLightPrimary

val NfccDestructiveRust = SageLightError
val NfccDanger = SageLightError
val NfccSuccess = SageLightPrimary
val NfccWarning = Color(0xFFB87514)

val NfccBrandNavy = SageLightPrimary
val NfccBrandNavyLight = SageLightSecondary
val NfccBrandAccent = SageDarkPrimary
val NfccBrandIce = SageLightPrimaryContainer
val NfccSkyTeal = SageDarkTertiary
val NfccLightSurfaceVariant = SageLightSurfaceVariant
val NfccDarkSurfaceVariant = SageDarkSurfaceVariant

val ChatLightColorScheme = lightColorScheme(
    primary = SageLightPrimary,
    onPrimary = SageLightOnPrimary,
    primaryContainer = SageLightPrimaryContainer,
    onPrimaryContainer = SageLightOnPrimaryContainer,
    secondary = SageLightSecondary,
    onSecondary = SageLightOnSecondary,
    secondaryContainer = SageLightSecondaryContainer,
    onSecondaryContainer = SageLightOnSecondaryContainer,
    tertiary = SageLightTertiary,
    onTertiary = SageLightOnTertiary,
    tertiaryContainer = SageLightTertiaryContainer,
    onTertiaryContainer = SageLightOnTertiaryContainer,
    error = SageLightError,
    onError = SageLightOnError,
    errorContainer = SageLightErrorContainer,
    onErrorContainer = SageLightOnErrorContainer,
    background = SageLightBackground,
    onBackground = SageLightOnBackground,
    surface = SageLightSurface,
    onSurface = SageLightOnSurface,
    surfaceVariant = SageLightSurfaceVariant,
    onSurfaceVariant = SageLightOnSurfaceVariant,
    outline = SageLightOutline,
    outlineVariant = SageLightOutlineVariant,
    scrim = SageLightScrim,
    inverseSurface = SageLightInverseSurface,
    inverseOnSurface = SageLightInverseOnSurface,
    inversePrimary = SageLightInversePrimary,
    surfaceDim = SageLightSurfaceDim,
    surfaceBright = SageLightSurfaceBright,
    surfaceContainerLowest = SageLightSurfaceContainerLowest,
    surfaceContainerLow = SageLightSurfaceContainerLow,
    surfaceContainer = SageLightSurfaceContainer,
    surfaceContainerHigh = SageLightSurfaceContainerHigh,
    surfaceContainerHighest = SageLightSurfaceContainerHighest,
)

val ChatDarkColorScheme = darkColorScheme(
    primary = SageDarkPrimary,
    onPrimary = SageDarkOnPrimary,
    primaryContainer = SageDarkPrimaryContainer,
    onPrimaryContainer = SageDarkOnPrimaryContainer,
    secondary = SageDarkSecondary,
    onSecondary = SageDarkOnSecondary,
    secondaryContainer = SageDarkSecondaryContainer,
    onSecondaryContainer = SageDarkOnSecondaryContainer,
    tertiary = SageDarkTertiary,
    onTertiary = SageDarkOnTertiary,
    tertiaryContainer = SageDarkTertiaryContainer,
    onTertiaryContainer = SageDarkOnTertiaryContainer,
    error = SageDarkError,
    onError = SageDarkOnError,
    errorContainer = SageDarkErrorContainer,
    onErrorContainer = SageDarkOnErrorContainer,
    background = SageDarkBackground,
    onBackground = SageDarkOnBackground,
    surface = SageDarkSurface,
    onSurface = SageDarkOnSurface,
    surfaceVariant = SageDarkSurfaceVariant,
    onSurfaceVariant = SageDarkOnSurfaceVariant,
    outline = SageDarkOutline,
    outlineVariant = SageDarkOutlineVariant,
    scrim = SageDarkScrim,
    inverseSurface = SageDarkInverseSurface,
    inverseOnSurface = SageDarkInverseOnSurface,
    inversePrimary = SageDarkInversePrimary,
    surfaceDim = SageDarkSurfaceDim,
    surfaceBright = SageDarkSurfaceBright,
    surfaceContainerLowest = SageDarkSurfaceContainerLowest,
    surfaceContainerLow = SageDarkSurfaceContainerLow,
    surfaceContainer = SageDarkSurfaceContainer,
    surfaceContainerHigh = SageDarkSurfaceContainerHigh,
    surfaceContainerHighest = SageDarkSurfaceContainerHighest,
)

private val LightColorScheme = ChatLightColorScheme
private val DarkColorScheme = ChatDarkColorScheme

private val NfccTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.8).sp
    ),
    displayMedium = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.6).sp
    ),
    displaySmall = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = NFCCFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)

private val NfccShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun fontScaleMultiplier(scaleKey: String): Float = when (scaleKey.lowercase()) {
    "small" -> 0.88f
    "large" -> 1.15f
    "xlarge" -> 1.28f
    else -> 1.0f
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NFCCTheme(
    content: @Composable () -> Unit
) {
    val themeMode by AppSettingsPrefs.themeMode.collectAsState()
    val fontScaleKey by AppSettingsPrefs.fontScale.collectAsState()

    val isDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity, fontScaleKey) {
        Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale * fontScaleMultiplier(fontScaleKey)
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = NfccTypography,
            shapes = NfccShapes,
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}
