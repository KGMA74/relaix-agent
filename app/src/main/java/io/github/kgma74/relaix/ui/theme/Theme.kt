package io.github.kgma74.relaix.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// `surface` is the card colour and `background` the page behind it: kept apart
// so a card reads as a card without leaning on elevation shadows.
//
// `outline` is a control's edge (Material draws text fields with it) and
// `outlineVariant` the hairline of cards and dividers — --input and --border
// on the dashboard.
private val DarkColorScheme = darkColorScheme(
    primary = ActionDark,
    onPrimary = OnActionDark,
    primaryContainer = SubtleDark,
    onPrimaryContainer = InkDark,
    secondary = MutedInkDark,
    onSecondary = BackgroundDark,
    // Drives the pill behind a selected navigation item; left undefined it
    // falls back to Material's purple and undoes the palette.
    secondaryContainer = SubtleDark,
    onSecondaryContainer = InkDark,
    background = BackgroundDark,
    onBackground = InkDark,
    surface = CardDark,
    onSurface = InkDark,
    surfaceVariant = SubtleDark,
    onSurfaceVariant = MutedInkDark,
    surfaceContainer = CardDark,
    surfaceContainerHigh = CardDark,
    surfaceContainerHighest = SubtleDark,
    error = StatusBadDark,
    outline = InputDark,
    outlineVariant = BorderDark,
)

private val LightColorScheme = lightColorScheme(
    primary = ActionLight,
    onPrimary = OnActionLight,
    primaryContainer = SubtleLight,
    onPrimaryContainer = InkLight,
    secondary = MutedInkLight,
    onSecondary = CardLight,
    secondaryContainer = SubtleLight,
    onSecondaryContainer = InkLight,
    background = BackgroundLight,
    onBackground = InkLight,
    surface = CardLight,
    onSurface = InkLight,
    surfaceVariant = SubtleLight,
    onSurfaceVariant = MutedInkLight,
    surfaceContainer = CardLight,
    surfaceContainerHigh = CardLight,
    surfaceContainerHighest = SubtleLight,
    error = StatusBadLight,
    outline = InputLight,
    outlineVariant = BorderLight,
)

/** Buttons and fields 10dp, cards 12dp, the screen and the sheets 18dp. */
private val RelaixShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(18.dp),
)

/**
 * Semantic status colours, resolved once per theme.
 *
 * Screens ask for "this is a problem" rather than picking a red, so every
 * state stays legible in both themes — the red that reads well on white is
 * muddy on near-black, and the reverse.
 */
data class StatusColors(
    val ok: Color,
    val waiting: Color,
    val bad: Color,
)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(ok = StatusOkLight, waiting = StatusWaitingLight, bad = StatusBadLight)
}

/** The lit screen (Lcd): its own ground and its own inks, readable on it. */
data class LcdColors(
    val ground: Color,
    val ink: Color,
    val muted: Color,
    val bad: Color,
)

private val LcdLight = LcdColors(Color(0xFFDBE3CF), Color(0xFF1F2419), Color(0xFF4D5542), Color(0xFFA3231A))
private val LcdDark = LcdColors(Color(0xFFB9C2A8), Color(0xFF1F2419), Color(0xFF454C3A), Color(0xFF8F1D14))

val LocalLcdColors = staticCompositionLocalOf { LcdLight }

/**
 * Dynamic colour is deliberately not used. This app is read as an instrument,
 * and letting "connected" become whatever the wallpaper suggests would undo
 * the one thing the palette exists for.
 */
@Composable
fun RelaixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) {
        StatusColors(ok = StatusOkDark, waiting = StatusWaitingDark, bad = StatusBadDark)
    } else {
        StatusColors(ok = StatusOkLight, waiting = StatusWaitingLight, bad = StatusBadLight)
    }

    CompositionLocalProvider(
        LocalStatusColors provides statusColors,
        LocalLcdColors provides if (darkTheme) LcdDark else LcdLight,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = RelaixShapes,
            content = content,
        )
    }
}
