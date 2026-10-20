package app.meridian.core.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.meridian.core.R
import app.meridian.core.state.CoreState
import app.meridian.core.state.Screen
import app.meridian.core.state.ThemeMode
import app.meridian.core.ui.theme.Accent
import app.meridian.core.ui.theme.LocalCoreColors

/** The shared "M" mark: two stems joined by a central V. */
@Composable
fun MLogo(logoSize: Dp = 40.dp) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(logoSize)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.82f)
            lineTo(w * 0.18f, h * 0.18f)
            lineTo(w * 0.5f, h * 0.56f)
            lineTo(w * 0.82f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.82f)
        }
        drawPath(path, color, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Bright panel. The page behind it stays as it is. Words on the panel are ink. */
@Composable
fun MCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val core = LocalCoreColors.current
    val shape = RoundedCornerShape(16.dp)
    val line = if (CoreState.highContrast) 2.dp else 1.dp
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind { drawMysticGlow(core.glow) }
            .background(core.card, shape)
            .border(line, core.cardLine, shape)
            .padding(16.dp)
    ) {
        val parent = MaterialTheme.colorScheme
        MaterialTheme(
            colorScheme = parent.copy(
                primary = core.onCard,
                onPrimary = core.card,
                background = core.card,
                onBackground = core.onCard,
                surface = core.card,
                onSurface = core.onCard,
                surfaceVariant = core.cardSoft,
                onSurfaceVariant = core.onCardMuted,
                outline = core.onCard,
                surfaceContainer = core.card,
                surfaceContainerHigh = core.card,
                surfaceContainerLow = core.cardSoft,
                surfaceContainerLowest = core.card,
                surfaceContainerHighest = core.card
            ),
            typography = MaterialTheme.typography
        ) {
            CompositionLocalProvider(LocalContentColor provides core.onCard) {
                Column(content = content)
            }
        }
    }
}

private fun DrawScope.drawMysticGlow(glow: Color) {
    val pad = 8.dp.toPx()
    drawRoundRect(
        color = glow.copy(alpha = 0.28f),
        topLeft = Offset(-pad, -pad),
        size = Size(size.width + pad * 2f, size.height + pad * 2f),
        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
    )
}

@Composable
fun MButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    primary: Boolean = true,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val handle: () -> Unit = {
        if (CoreState.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
    val shape = RoundedCornerShape(12.dp)
    val m = modifier.height(52.dp)
    if (primary) {
        Button(onClick = handle, enabled = enabled, modifier = m, shape = shape) { Text(text) }
    } else {
        OutlinedButton(onClick = handle, enabled = enabled, modifier = m, shape = shape) { Text(text) }
    }
}

@Composable
fun SubHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.btn_back)) }
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
            maxLines = 2
        )
    }
}

@Composable
fun LabeledValue(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ProgressDots(count: Int, current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(if (i == current) 10.dp else 8.dp)
                    .background(
                        if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape
                    )
            )
        }
    }
}

@Composable
fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(56.dp)
                    .background(
                        if (on) MaterialTheme.colorScheme.primary else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ToggleRow(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (desc != null) {
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) } }
    )
}

@Composable
fun CoreNav(selected: Screen, onSelect: (Screen) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Screen.HOME to R.string.nav_home,
                Screen.MODELS to R.string.nav_models,
                Screen.SETTINGS to R.string.nav_settings
            ).forEach { (screen, labelRes) ->
                val on = screen == selected
                Box(
                    Modifier.weight(1f).height(44.dp).clickable { onSelect(screen) },
                    contentAlignment = Alignment.Center
                ) {
                    val dark = CoreState.theme == ThemeMode.DARK
                    Text(
                        stringResource(labelRes),
                        color = when {
                            on && dark -> Color.White
                            on -> MaterialTheme.colorScheme.onBackground
                            dark -> Color(0xFFE4E0D6)
                            else -> Color(0xFF2A3140)
                        },
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

/** Ambient core glow: slow breathing light from the centre. Not drawn at all when motion is reduced. */
@Composable
fun GlowBackground(modifier: Modifier = Modifier) {
    if (CoreState.reduceMotion) return
    val transition = rememberInfiniteTransition(label = "core-glow")
    val alpha by transition.animateFloat(
        initialValue = 0.04f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "core-glow-alpha"
    )
    Box(modifier.drawBehind { drawCoreGlow(alpha) })
}

private fun DrawScope.drawCoreGlow(alpha: Float) {
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Accent.copy(alpha = alpha), Color.Transparent),
            center = center,
            radius = size.minDimension * 0.6f
        )
    )
}
