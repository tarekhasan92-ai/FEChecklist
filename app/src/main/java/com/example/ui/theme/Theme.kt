package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val FirozaTeal = Color(0xFF0B7A6E)
val FirozaTealDark = Color(0xFF09645A)
val FirozaTealLight = Color(0xFF2DD4BF)

val Stone50 = Color(0xFFFAFAF9)
val Stone100 = Color(0xFFF5F5F4)
val Stone200 = Color(0xFFE7E5E4)
val Stone300 = Color(0xFFD6D3D1)
val Stone400 = Color(0xFFA8A29E)
val Stone500 = Color(0xFF78716C)
val Stone600 = Color(0xFF57534E)
val Stone700 = Color(0xFF44403C)
val Stone800 = Color(0xFF292524)
val Stone900 = Color(0xFF1C1917)
val Stone950 = Color(0xFF0C0A09)

@Immutable
data class FirozaSemanticColors(
    val tealPrimary: Color,
    val tealContainer: Color,
    val tealBorder: Color,
    val tealOnContainer: Color,
    val emeraldText: Color,
    val emeraldContainer: Color,
    val emeraldBorder: Color,
    val amberContainer: Color,
    val amberBorder: Color,
    val redText: Color,
    val redContainer: Color,
    val redBorder: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val subtleBackground: Color,
    val mutedText: Color,
)

private val LightSemanticColors = FirozaSemanticColors(
    tealPrimary = FirozaTeal,
    tealContainer = Color(0xFFF0FDFA),
    tealBorder = Color(0xFF99F6E4),
    tealOnContainer = Color(0xFF0F766E),
    emeraldText = Color(0xFF047857),
    emeraldContainer = Color(0xFFECFDF5),
    emeraldBorder = Color(0xFFA7F3D0),
    amberContainer = Color(0xFFFFFBEB),
    amberBorder = Color(0xFFFDE68A),
    redText = Color(0xFFDC2626),
    redContainer = Color(0xFFFEF2F2),
    redBorder = Color(0xFFFECACA),
    cardSurface = Color.White,
    cardBorder = Stone200,
    subtleBackground = Stone100,
    mutedText = Stone600,
)

private val DarkSemanticColors = FirozaSemanticColors(
    tealPrimary = FirozaTealLight,
    tealContainer = Color(0xFF042F2E),
    tealBorder = Color(0xFF115E59),
    tealOnContainer = Color(0xFF5EEAD4),
    emeraldText = Color(0xFF34D399),
    emeraldContainer = Color(0xFF022C22),
    emeraldBorder = Color(0xFF065F46),
    amberContainer = Color(0xFF291D05),
    amberBorder = Color(0xFF78350F),
    redText = Color(0xFFF87171),
    redContainer = Color(0xFF2A0A0A),
    redBorder = Color(0xFF7F1D1D),
    cardSurface = Stone900,
    cardBorder = Stone800,
    subtleBackground = Stone800,
    mutedText = Stone400,
)

val LocalFirozaColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = FirozaTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF0F766E),
    secondary = Stone700,
    onSecondary = Color.White,
    secondaryContainer = Stone200,
    onSecondaryContainer = Stone900,
    background = Stone50,
    onBackground = Stone900,
    surface = Color.White,
    onSurface = Stone900,
    surfaceVariant = Stone100,
    onSurfaceVariant = Stone600,
    outline = Stone300,
    outlineVariant = Stone200,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFF991B1B),
)

private val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = FirozaTealLight,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = Stone300,
    onSecondary = Stone900,
    secondaryContainer = Stone800,
    onSecondaryContainer = Stone100,
    background = Stone950,
    onBackground = Stone100,
    surface = Stone900,
    onSurface = Stone100,
    surfaceVariant = Stone800,
    onSurfaceVariant = Stone400,
    outline = Stone700,
    outlineVariant = Stone800,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
)

val HindSiliguriFontFamily = FontFamily(
    Font(R.font.hind_siliguri, FontWeight.Normal),
    Font(R.font.hind_siliguri, FontWeight.Medium),
    Font(R.font.hind_siliguri, FontWeight.SemiBold),
    Font(R.font.hind_siliguri, FontWeight.Bold),
)

val IbmPlexMonoFontFamily = FontFamily(
    Font(R.font.ibm_plex_mono, FontWeight.Normal),
    Font(R.font.ibm_plex_mono, FontWeight.SemiBold),
)

val FirozaTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = HindSiliguriFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

val FirozaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun FirozaChecklistTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalFirozaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = FirozaTypography,
            shapes = FirozaShapes,
            content = content,
        )
    }
}
