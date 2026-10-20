package app.meridian.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import app.meridian.core.state.CoreState
import app.meridian.core.state.ThemeMode

val Accent = Color(0xFFF4F1EA)
private val DarkBg = Color(0xFF000000)
private val DarkSurface = Color(0xFF141416)
private val OnDark = Color(0xFFF7F4EE)
private val OnDarkMuted = Color(0xFFF3EFE6)
private val LightBg = Color(0xFFF3F1EC)
private val LightSurface = Color(0xFFF7F5F1)
private val Ink = Color(0xFF12141A)
private val CardFill = Color(0xFF101114)
private val CardSoft = Color(0xFF1A1C22)
private val CardMuted = Color(0xFFD5D0C6)
private val CardInk = Color(0xFFF7F4EE)
private val CardLine = Color(0xFFF4F1EA)

/** Dark panels. White type. A still grid, not a pulse. */
@Immutable
data class CoreColors(
    val card: Color,
    val onCard: Color,
    val onCardMuted: Color,
    val cardLine: Color,
    val glow: Color,
    val cardSoft: Color
)

val LocalCoreColors = staticCompositionLocalOf {
    CoreColors(CardFill, CardInk, CardMuted, CardLine, Accent, CardSoft)
}

@Composable
fun MeridianCoreTheme(content: @Composable () -> Unit) {
    val hc = CoreState.highContrast
    val scheme = if (CoreState.theme == ThemeMode.DARK) {
        darkColorScheme(
            primary = Accent,
            onPrimary = Ink,
            background = DarkBg,
            onBackground = OnDark,
            surface = DarkSurface,
            onSurface = OnDark,
            onSurfaceVariant = OnDarkMuted,
            outline = if (hc) Color.White else Accent,
            error = Color(0xFFFF8A80)
        )
    } else {
        lightColorScheme(
            primary = Ink,
            onPrimary = Color.White,
            background = LightBg,
            onBackground = Ink,
            surface = LightSurface,
            onSurface = Ink,
            onSurfaceVariant = Color(0xFF1E2430),
            outline = if (hc) Ink else Color(0xFF8A8478),
            error = Color(0xFFB3261E)
        )
    }
    val cards = if (CoreState.theme == ThemeMode.DARK) {
        CoreColors(
            card = CardFill,
            onCard = CardInk,
            onCardMuted = if (hc) CardInk else CardMuted,
            cardLine = CardLine,
            glow = CardLine,
            cardSoft = CardSoft
        )
    } else {
        CoreColors(
            card = Color(0xFFF7F5F1),
            onCard = Ink,
            onCardMuted = if (hc) Ink else Color(0xFF2A3140),
            cardLine = Color(0xFF8A8478),
            glow = Color(0xFF8A8478),
            cardSoft = Color(0xFFE6E0D4)
        )
    }
    CompositionLocalProvider(LocalCoreColors provides cards) {
        MaterialTheme(
            colorScheme = scheme,
            typography = scaledTypography(CoreState.textSize.scale),
            content = content
        )
    }
}

private fun scaledTypography(s: Float): Typography {
    val d = Typography()
    fun TextStyle.sc() = copy(fontSize = fontSize * s)
    return Typography(
        headlineSmall = d.headlineSmall.sc(),
        titleLarge = d.titleLarge.sc(),
        titleMedium = d.titleMedium.sc(),
        titleSmall = d.titleSmall.sc(),
        bodyLarge = d.bodyLarge.sc(),
        bodyMedium = d.bodyMedium.sc(),
        bodySmall = d.bodySmall.sc(),
        labelLarge = d.labelLarge.sc()
    )
}
