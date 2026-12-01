package ch.rolfwalker.arbeitsplan.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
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
import ch.rolfwalker.arbeitsplan.core.Format

/** Design tokens. Material 3 with Material You colours, the clay palette as accents. */
@Immutable
data class Tokens(
    val dark: Boolean,
    val accent: Color,
    val peach: Color,
    val warn: Color,
    val background: Color,
    val card: Color,
    val fg2: Color,
    val fg3: Color,
) {
    /** Colour of a shift type, readable on the current background. */
    fun shift(hex: String?): Color = Color(Format.color(hex, accent.toArgbInt()))

    /** Text colour that stays readable on a shift colour (the palette is pastel). */
    fun onShift(): Color = Color(0xFF11151C)
}

private fun Color.toArgbInt(): Int =
    (alpha * 255).toInt() shl 24 or ((red * 255).toInt() shl 16) or ((green * 255).toInt() shl 8) or (blue * 255).toInt()

private val LightTokens = Tokens(
    dark = false,
    accent = Color(0xFF1F3A5F), peach = Color(0xFFE8A87C), warn = Color(0xFFB7791F),
    background = Color(0xFFEEF1F8), card = Color(0xFFFFFFFF), fg2 = Color(0xFF5B6573), fg3 = Color(0xFF9AA2B1),
)

private val DarkTokens = Tokens(
    dark = true,
    accent = Color(0xFF9EC5FF), peach = Color(0xFFE8A87C), warn = Color(0xFFF6C454),
    background = Color(0xFF0B0E14), card = Color(0xFF1B2028), fg2 = Color(0xFFA3ADBD), fg3 = Color(0xFF5E6676),
)

val LocalTok = staticCompositionLocalOf { LightTokens }

val Tok: Tokens @Composable get() = LocalTok.current

@Composable
fun ArbeitsplanTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val t = if (dark) DarkTokens else LightTokens
    val context = LocalContext.current
    // Material You from Android 12 on; the fixed palette keeps older devices on brand.
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = t.accent, background = t.background, surface = t.background,
            surfaceContainer = t.card, surfaceContainerLow = t.card, surfaceContainerHigh = Color(0xFF232A35),
            onSurfaceVariant = t.fg2,
        )
        else -> lightColorScheme(
            primary = t.accent, background = t.background, surface = t.background,
            surfaceContainer = t.card, surfaceContainerLow = t.card, surfaceContainerHigh = Color(0xFFF6F8FC),
            onSurfaceVariant = t.fg2,
        )
    }
    CompositionLocalProvider(LocalTok provides t) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
