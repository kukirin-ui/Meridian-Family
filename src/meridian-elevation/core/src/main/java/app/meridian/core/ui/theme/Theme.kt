package app.meridian.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import app.meridian.core.state.CoreState
import app.meridian.core.state.ThemeMode

val Accent = Color(0xFFE4E2DC)
private val DarkBg = Color(0xFF000000)
private val DarkSurface = Color(0xFF141416)
private val DarkBorder = Color(0xFF2C2C30)
private val OnDark = Color(0xFFE4E2DC)
private val LightBg = Color(0xFFF3F1EC)
private val LightSurface = Color(0xFFF7F5F1)
private val LightBorder = Color(0xFFD5D9E0)

@Composable
fun MeridianCoreTheme(content: @Composable () -> Unit) {
    val hc = CoreState.highContrast
    val scheme = if (CoreState.theme == ThemeMode.DARK) {
        darkColorScheme(
            primary = Accent,
            onPrimary = DarkBg,
            background = DarkBg,
            onBackground = if (hc) Color(0xFFF4F1EA) else OnDark,
            surface = DarkSurface,
            onSurface = if (hc) Color(0xFFF4F1EA) else OnDark,
            onSurfaceVariant = if (hc) Color(0xFFD0D4DC) else Color(0xFF9A9A96),
            outline = if (hc) Color(0xFF8A909C) else DarkBorder,
            error = Color(0xFFFF8A80)
        )
    } else {
        lightColorScheme(
            primary = DarkBg,
            onPrimary = Color.White,
            background = LightBg,
            onBackground = DarkBg,
            surface = LightSurface,
            onSurface = DarkBg,
            onSurfaceVariant = Color(0xFF5A606B),
            outline = LightBorder,
            error = Color(0xFFB3261E)
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = scaledTypography(CoreState.textSize.scale),
        content = content
    )
}

private fun scaledTypography(s: Float): Typography {
    val d = Typography()
    fun TextStyle.sc() = copy(fontSize = fontSize * s)
    return Typography(
        headlineSmall = d.headlineSmall.sc(),
        titleLarge = d.titleLarge.sc(),
        titleMedium = d.titleMedium.sc(),
        bodyLarge = d.bodyLarge.sc(),
        bodyMedium = d.bodyMedium.sc(),
        labelLarge = d.labelLarge.sc()
    )
}
