package io.github.kgma74.relaix.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kgma74.relaix.jobs.JobRecord
import io.github.kgma74.relaix.jobs.JobState
import io.github.kgma74.relaix.ui.theme.LocalLcdColors

/** One message crossing one half of the strip. */
private class Flight(val id: Long, val out: Boolean, val failed: Boolean) {
    val at = Animatable(0f)
}

private const val MAX_FLIGHTS = 8
private const val CROSSING_MILLIS = 900
private const val MAX_WAITING = 6

/**
 * The way of a message through this phone: from the gateway, to the phone, to
 * the mobile network — the console's relay board, on one line of the screen (Lcd).
 *
 * Every message that crosses is a real one, read from the ledger; nothing
 * moves when nothing happens. A line is broken where messages cannot pass.
 * With animations turned off in Android's settings, crossings are instant.
 *
 * @param reachable the stream to the gateway is open.
 * @param ready the phone can send.
 * @param fault a broken line is a problem, not only a link still to make.
 */
@Composable
fun Relay(
    jobs: List<JobRecord>?,
    reachable: Boolean,
    ready: Boolean,
    fault: Boolean,
    modifier: Modifier = Modifier,
) {
    val flights = remember { mutableStateListOf<Flight>() }
    // What each message was at the last look; null before the first one, whose
    // rows are history and not arrivals.
    val known = remember { arrayOfNulls<Map<String, JobState>>(1) }
    val counter = remember { longArrayOf(0) }

    LaunchedEffect(jobs) {
        if (jobs == null) return@LaunchedEffect
        val before = known[0]
        known[0] = jobs.associate { it.jobId to it.status }
        if (before == null) return@LaunchedEffect
        // Oldest first, so a burst crosses in the order it was sent. Rows older
        // than all those known are an older page being read, not arrivals.
        val newest = jobs.filter { it.jobId in before }.maxOfOrNull { it.receivedAtMillis } ?: 0L
        for (job in jobs.asReversed()) {
            val was = before[job.jobId]
            val arrived = was == null && job.receivedAtMillis >= newest
            val finished = job.status == JobState.SENT || job.status == JobState.FAILED
            val left = finished && (arrived || was == JobState.ACCEPTED || was == JobState.SENDING)
            if (arrived && flights.size < MAX_FLIGHTS) {
                flights += Flight(counter[0]++, out = false, failed = false)
            }
            if (left && flights.size < MAX_FLIGHTS) {
                flights += Flight(counter[0]++, out = true, failed = job.status == JobState.FAILED)
            }
        }
    }

    flights.forEach { flight ->
        key(flight.id) {
            LaunchedEffect(Unit) {
                // Those of a burst follow one another instead of overlapping.
                val ahead = flights.indexOf(flight).coerceAtLeast(0)
                flight.at.animateTo(1f, tween(CROSSING_MILLIS, delayMillis = ahead * 140, easing = FastOutSlowInEasing))
                flights.remove(flight)
            }
        }
    }

    val waiting = jobs.orEmpty().count { !it.status.isTerminal }
    val lcd = LocalLcdColors.current
    val broken = if (fault) lcd.bad else lcd.ink

    Column(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = when {
                !reachable -> "Le serveur n'est pas joint"
                !ready -> "Aucun message ne peut partir de ce téléphone"
                waiting > 0 -> "$waiting en cours d'envoi"
                else -> "Les messages peuvent partir"
            }
        },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
            val y = size.height - 8.dp.toPx()
            val inset = 24.dp.toPx()
            val gateway = Offset(inset, y)
            val phone = Offset(size.width / 2, y)
            val network = Offset(size.width - inset, y)
            val moving = waiting > 0 && ready && reachable

            line(gateway, phone, open = reachable, dashed = moving, color = if (reachable) lcd.ink else broken)
            line(phone, network, open = ready, dashed = moving, color = if (ready) lcd.ink else broken)
            station(gateway, lcd.ink, filled = true)
            station(network, if (ready) lcd.ink else broken, filled = ready)
            station(phone, if (ready && reachable) lcd.ink else broken, filled = ready && reachable)

            // Those the phone holds, above it: hollow while they cannot leave.
            val n = waiting.coerceAtMost(MAX_WAITING)
            val step = 19.dp.toPx()
            repeat(n) { i ->
                val at = Offset(phone.x + (i - (n - 1) / 2f) * step, y - 19.dp.toPx())
                slip(at, if (ready) lcd.ink else broken, lcd.ground, hollow = !ready)
            }
            for (f in flights) {
                val t = f.at.value
                if (t <= 0f) continue
                val from = if (f.out) phone else gateway
                val to = if (f.out) network else phone
                // A failed one drops off the line before the end.
                val lost = if (f.failed && t > 0.6f) (t - 0.6f) / 0.4f else 0f
                val alpha = minOf(1f, t / 0.12f, (1f - t) / 0.12f).coerceIn(0f, 1f)
                slip(
                    Offset(from.x + (to.x - from.x) * t, y + lost * 8.dp.toPx()),
                    (if (f.failed) lcd.bad else lcd.ink).copy(alpha = alpha),
                    lcd.ground.copy(alpha = alpha),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Serveur" to TextAlign.Start, "Ce téléphone" to TextAlign.Center, "Réseau" to TextAlign.End).forEach { (label, align) ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = lcd.muted,
                    textAlign = align,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun DrawScope.line(from: Offset, to: Offset, open: Boolean, dashed: Boolean, color: Color) {
    val width = 2.dp.toPx()
    val gap = 7.dp.toPx()
    val a = from.copy(x = from.x + gap)
    val b = to.copy(x = to.x - gap)
    if (open) {
        val dash = 6.dp.toPx()
        drawLine(color, a, b, width, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(dash, dash)) else null)
        return
    }
    val hole = 11.dp.toPx()
    val middle = (a.x + b.x) / 2
    drawLine(color, a, a.copy(x = middle - hole), width)
    drawLine(color, b.copy(x = middle + hole), b, width)
}

private fun DrawScope.station(at: Offset, color: Color, filled: Boolean) {
    val radius = 4.dp.toPx()
    if (filled) {
        drawCircle(color, radius, at)
    } else {
        drawCircle(color, radius, at, style = Stroke(2.dp.toPx()))
    }
}

/** A message, as small as it can be and still read as one. */
private fun DrawScope.slip(center: Offset, color: Color, ink: Color, hollow: Boolean = false) {
    val u = 1.dp.toPx()
    val left = center.x - 7.5f * u
    val top = center.y - 6f * u
    val bubble = Path().apply {
        addRoundRect(RoundRect(Rect(Offset(left, top), Size(15f * u, 10f * u)), CornerRadius(2.5f * u)))
        op(
            this,
            Path().apply {
                moveTo(left + 3f * u, top + 9f * u)
                lineTo(left + 3f * u, top + 13f * u)
                lineTo(left + 7.5f * u, top + 9f * u)
                close()
            },
            PathOperation.Union,
        )
    }
    if (hollow) drawPath(bubble, color, style = Stroke(1.2f * u)) else drawPath(bubble, color)
    val text = if (hollow) color else ink
    drawLine(text, Offset(left + 3.5f * u, top + 3.6f * u), Offset(left + 11.5f * u, top + 3.6f * u), u)
    drawLine(text, Offset(left + 3.5f * u, top + 6.2f * u), Offset(left + 8.5f * u, top + 6.2f * u), u)
}
