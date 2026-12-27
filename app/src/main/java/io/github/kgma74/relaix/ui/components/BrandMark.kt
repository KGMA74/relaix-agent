package io.github.kgma74.relaix.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The Relaix mark: a relay, two stations and the hop between them. The console's favicon. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val tile = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier = modifier.size(size)) {
        val u = this.size.width / 32f
        drawRoundRect(tile, cornerRadius = CornerRadius(6f * u))
        // M7 24V12 M25 24V8 M7 12l9 6 9-10
        val relay = Path().apply {
            moveTo(7f * u, 24f * u)
            lineTo(7f * u, 12f * u)
            moveTo(25f * u, 24f * u)
            lineTo(25f * u, 8f * u)
            moveTo(7f * u, 12f * u)
            lineTo(16f * u, 18f * u)
            lineTo(25f * u, 8f * u)
        }
        drawPath(relay, ink, style = Stroke(width = 2.4f * u, cap = StrokeCap.Square, join = StrokeJoin.Miter))
    }
}
