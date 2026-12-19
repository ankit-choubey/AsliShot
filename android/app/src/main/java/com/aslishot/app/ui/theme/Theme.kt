package com.aslishot.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aslishot.app.R

// Brand: deep teal = trust and evidence; amber = attention, never alarm; slate = neutral.
private val Teal10 = Color(0xFF00201E)
private val Teal30 = Color(0xFF00504C)
private val Teal40 = Color(0xFF0C6B66)
private val Teal80 = Color(0xFF7CD6CD)
private val Teal90 = Color(0xFFCDEDE9)
private val Slate40 = Color(0xFF3F5F7A)
private val Slate80 = Color(0xFFA9C8E6)
private val Slate90 = Color(0xFFD6E6F5)
private val Amber40 = Color(0xFF8A5300)
private val Amber80 = Color(0xFFFFB95C)
private val Amber90 = Color(0xFFFFE0B8)
private val Ink = Color(0xFF0E1B24)

private val LightColors = lightColorScheme(
    primary = Teal40, onPrimary = Color.White, primaryContainer = Teal90, onPrimaryContainer = Teal10,
    secondary = Slate40, onSecondary = Color.White, secondaryContainer = Slate90, onSecondaryContainer = Color(0xFF0B1D2C),
    tertiary = Amber40, onTertiary = Color.White, tertiaryContainer = Amber90, onTertiaryContainer = Color(0xFF2C1700),
    background = Color(0xFFF5F8F7), onBackground = Ink,
    surface = Color(0xFFFFFFFF), onSurface = Ink,
    surfaceVariant = Color(0xFFE3ECEA), onSurfaceVariant = Color(0xFF3F4947),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF0F5F4), surfaceContainer = Color(0xFFEAF1EF),
    surfaceContainerHigh = Color(0xFFE4ECEA), surfaceContainerHighest = Color(0xFFDDE6E4),
    outline = Color(0xFF6F7977), outlineVariant = Color(0xFFBEC9C6),
    error = Color(0xFFBA1A1A), onError = Color.White, errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Teal80, onPrimary = Color(0xFF003734), primaryContainer = Teal30, onPrimaryContainer = Teal90,
    secondary = Slate80, onSecondary = Color(0xFF0F3149), secondaryContainer = Color(0xFF274861), onSecondaryContainer = Slate90,
    tertiary = Amber80, onTertiary = Color(0xFF482900), tertiaryContainer = Color(0xFF693D00), onTertiaryContainer = Amber90,
    background = Color(0xFF0D1514), onBackground = Color(0xFFDDE4E2),
    surface = Color(0xFF111A19), onSurface = Color(0xFFDDE4E2),
    surfaceVariant = Color(0xFF3F4947), onSurfaceVariant = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFF0A1110), surfaceContainerLow = Color(0xFF161F1E), surfaceContainer = Color(0xFF1A2322),
    surfaceContainerHigh = Color(0xFF242E2D), surfaceContainerHighest = Color(0xFF2F3938),
    outline = Color(0xFF889391), outlineVariant = Color(0xFF3F4947),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
)

/** Extra semantic colours for check states, matched to light/dark. */
@Immutable
data class StatusColors(val measured: Color, val onMeasured: Color, val attention: Color, val onAttention: Color, val neutral: Color, val onNeutral: Color)

private val LightStatus = StatusColors(Teal90, Teal10, Amber90, Color(0xFF2C1700), Color(0xFFE3ECEA), Color(0xFF3F4947))
private val DarkStatus = StatusColors(Teal30, Teal90, Color(0xFF693D00), Amber90, Color(0xFF2F3938), Color(0xFFBEC9C6))

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: Int) = Font(
    R.font.inter_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))

private fun style(size: Int, line: Int, weight: Int, tracking: Double = 0.0) =
    TextStyle(fontFamily = Inter, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp)

private val AppTypography = Typography(
    displaySmall = style(34, 42, 700, -0.5),
    headlineMedium = style(28, 36, 700, -0.3),
    headlineSmall = style(24, 32, 700, -0.2),
    titleLarge = style(20, 28, 600),
    titleMedium = style(17, 24, 600),
    titleSmall = style(15, 20, 600),
    bodyLarge = style(16, 24, 400),
    bodyMedium = style(15, 22, 400),
    bodySmall = style(13, 18, 400),
    labelLarge = style(15, 20, 600, 0.1),
    labelMedium = style(13, 16, 600, 0.2),
    labelSmall = style(11, 16, 600, 0.4),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AsliShotTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
