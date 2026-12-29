package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.SyncCyan

@Composable
fun WaveformBars(
    peaks: List<Float>,
    activeColor: Color = SyncCyan,
    inactiveColor: Color = StudioTextMuted.copy(alpha = 0.4f),
    progress: Float = 1f,
    barWidth: Dp = 3.dp,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(42.dp),
) {
    val safePeaks = if (peaks.isEmpty()) List(28) { 0.12f } else peaks
    Canvas(modifier = modifier) {
        val count = safePeaks.size
        val step = size.width / count.coerceAtLeast(1)
        val bw = barWidth.toPx().coerceAtMost(step * 0.68f)
        val centerY = size.height / 2f

        safePeaks.forEachIndexed { idx, rawPeak ->
            val amp = rawPeak.coerceIn(0.08f, 1f)
            val barHeight = amp * size.height * 0.9f
            val x = idx * step + (step - bw) / 2f
            val fraction = idx.toFloat() / count.coerceAtLeast(1)
            val color = if (fraction <= progress) activeColor else inactiveColor
            drawRoundRect(
                color = color,
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(bw, barHeight),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f),
            )
        }
    }
}

@Composable
fun StrippedTrackLine(
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(28.dp),
) {
    Canvas(modifier = modifier) {
        val y = size.height / 2f
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        drawLine(
            color = PulseCoral.copy(alpha = 0.65f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 3f,
            pathEffect = dashEffect,
        )
        // Subtle diagonal strike ticks across the deleted original track
        val ticks = 8
        val step = size.width / ticks
        for (i in 0 until ticks) {
            val cx = step * i + step / 2f
            drawLine(
                color = PulseCoral.copy(alpha = 0.45f),
                start = Offset(cx - 5f, y - 5f),
                end = Offset(cx + 5f, y + 5f),
                strokeWidth = 2f,
            )
        }
    }
}

@Composable
fun LevelMeterBar(
    level: Float,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(10.dp),
) {
    Canvas(modifier = modifier) {
        val clamped = level.coerceIn(0f, 1f)
        drawRoundRect(
            color = Color(0xFF1F2432),
            size = size,
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )
        val fillColor = when {
            clamped > 0.85f -> PulseCoral
            clamped > 0.55f -> Color(0xFFFFB800)
            else -> SyncCyan
        }
        val fillWidth = (size.width * clamped).coerceAtLeast(if (clamped > 0.01f) 8f else 0f)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = fillColor,
                size = Size(fillWidth, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
        }
    }
}
