package app.blockgrid.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.blockgrid.R
import app.blockgrid.data.BlockStyle
import app.blockgrid.data.Settings
import app.blockgrid.data.ThemeMode

val LocalLookMode = staticCompositionLocalOf { GameLooks.Mode.LIGHT }

/** How blocks are drawn everywhere in the app. */
val LocalBlockStyle = staticCompositionLocalOf { BlockStyle.GEM }

/** True when the system asks for fewer animations. */
val LocalReducedMotion = staticCompositionLocalOf { false }

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, width: Float) = Font(
    R.font.rounded_flex,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

private val Regular = FontFamily(flex(400, 100f), flex(500, 100f), flex(600, 100f), flex(700, 100f))

/** Wide and heavy cut for scores and other hero text. */
val HeroFont = FontFamily(flex(800, 118f))

private fun TextStyle.regular() = copy(fontFamily = Regular)
private fun TextStyle.hero() = copy(fontFamily = HeroFont, fontWeight = FontWeight.ExtraBold)

private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.hero(), displayMedium = displayMedium.hero(), displaySmall = displaySmall.hero(),
        headlineLarge = headlineLarge.hero(), headlineMedium = headlineMedium.hero(), headlineSmall = headlineSmall.hero(),
        titleLarge = titleLarge.regular(), titleMedium = titleMedium.regular(), titleSmall = titleSmall.regular(),
        bodyLarge = bodyLarge.regular(), bodyMedium = bodyMedium.regular(), bodySmall = bodySmall.regular(),
        labelLarge = labelLarge.regular(), labelMedium = labelMedium.regular(), labelSmall = labelSmall.regular(),
    )
}

@Composable
fun AppTheme(settings: Settings, reducedMotion: Boolean, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val mode = if (!dark) GameLooks.Mode.LIGHT else if (settings.amoled) GameLooks.Mode.AMOLED else GameLooks.Mode.DARK
    val context = LocalContext.current
    val base = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        remember(dark) { if (dark) darkColorScheme() else expressiveLightColorScheme() }
    }
    val scheme = remember(base, mode) { if (mode == GameLooks.Mode.AMOLED) base.onBlack() else base }

    CompositionLocalProvider(
        LocalLookMode provides mode,
        LocalReducedMotion provides reducedMotion,
        LocalBlockStyle provides settings.blockStyle,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = if (reducedMotion) MotionScheme.standard() else MotionScheme.expressive(),
            typography = AppTypography,
            content = content,
        )
    }
}

private fun ColorScheme.onBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0E),
    surfaceContainer = Color(0xFF121214),
    surfaceContainerHigh = Color(0xFF1B1B1E),
    surfaceContainerHighest = Color(0xFF242428),
)
