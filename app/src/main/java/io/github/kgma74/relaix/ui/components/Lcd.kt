package io.github.kgma74.relaix.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kgma74.relaix.ui.theme.LocalLcdColors

/**
 * The lit screen of an old phone: the one coloured thing on a page. It holds
 * what the page is about — can this phone send, what is this code.
 */
@Composable
fun Lcd(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val lcd = LocalLcdColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(lcd.ground, MaterialTheme.shapes.large)
            .animateContentSize()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp),
        content = content,
    )
}

/** What the screen says, and under it what to know next. */
@Composable
fun LcdMessage(title: String, detail: String, modifier: Modifier = Modifier, bad: Boolean = false) {
    val lcd = LocalLcdColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.displaySmall, color = if (bad) lcd.bad else lcd.ink)
        Text(detail, style = MaterialTheme.typography.bodyLarge, color = lcd.muted)
    }
}

/** The line above: signal and carrier on the left, battery on the right, where phones have always had them. */
@Composable
fun LcdStatusLine(carrier: String, signal: Int, battery: Int?, charging: Boolean, batteryStopped: Boolean) {
    val lcd = LocalLcdColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SignalBars(signal, color = lcd.ink, off = lcd.ink.copy(alpha = 0.25f))
        Text(
            carrier,
            style = MaterialTheme.typography.labelMedium,
            color = lcd.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        if (battery != null) {
            val color = if (batteryStopped) lcd.bad else lcd.muted
            Text(
                if (charging) "En charge, $battery %" else "$battery %",
                style = MaterialTheme.typography.labelMedium,
                color = color,
            )
            BatteryCell(battery, color, Modifier.padding(start = 6.dp))
        }
    }
}

/** Four bars in a case. The number beside it is what is read aloud. */
@Composable
private fun BatteryCell(level: Int, color: Color, modifier: Modifier = Modifier) {
    val bars = ((level + 12) / 25).coerceIn(if (level > 0) 1 else 0, 4)
    Canvas(modifier.size(width = 28.dp, height = 13.dp)) {
        val line = 1.6.dp.toPx()
        val body = size.width - 3.dp.toPx()
        drawRoundRect(
            color,
            Offset(line / 2, line / 2),
            Size(body - line, size.height - line),
            CornerRadius(2.5.dp.toPx()),
            style = Stroke(line),
        )
        drawRoundRect(color, Offset(body + 0.8.dp.toPx(), size.height * 0.3f), Size(2.dp.toPx(), size.height * 0.4f), CornerRadius(1.dp.toPx()))
        val pad = line + 1.4.dp.toPx()
        val gap = 1.4.dp.toPx()
        val bar = (body - 2 * pad - 3 * gap) / 4
        repeat(bars) { i ->
            drawRect(color, Offset(pad + i * (bar + gap), pad), Size(bar, size.height - 2 * pad))
        }
    }
}
