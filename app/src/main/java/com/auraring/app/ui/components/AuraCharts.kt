package com.auraring.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auraring.app.model.MetricGuide
import com.auraring.app.model.SleepSegment
import com.auraring.app.model.SleepStageType
import com.auraring.app.ui.theme.AuraColors
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ScoreRingGauge(
    score: Int,
    label: String,
    accentStart: Color = AuraColors.Teal,
    accentEnd: Color = AuraColors.Cyan,
    size: Dp = 156.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 900),
        label = "scoreProgress"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 14.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = AuraColors.SurfaceBorder,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(accentStart, accentEnd, accentStart)),
                    startAngle = 135f,
                    sweepAngle = 270f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (score > 0) "$score" else "--",
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp),
                color = AuraColors.TextPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accentStart
            )
        }
    }
}

@Composable
fun SparklineChart(
    values: List<Int>,
    lineColor: Color = AuraColors.Coral,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(110.dp)
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = (values.minOrNull() ?: 40).toFloat() - 5f
        val maxVal = ((values.maxOrNull() ?: 120).toFloat() + 5f).coerceAtLeast(minVal + 10f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = (v - minVal) / (maxVal - minVal)
            val y = size.height - (norm * size.height * 0.85f) - (size.height * 0.08f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.32f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SleepHypnogram(
    segments: List<SleepSegment>,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(110.dp)
) {
    Canvas(modifier = modifier) {
        if (segments.isEmpty()) return@Canvas
        val totalSec = segments.sumOf { it.durationSec.coerceAtLeast(60) }.toFloat().coerceAtLeast(1f)
        var xCursor = 0f
        val rowHeight = size.height / 4f

        for (seg in segments) {
            val w = (seg.durationSec.coerceAtLeast(60) / totalSec) * size.width
            val (rowIndex, color) = when (seg.type) {
                SleepStageType.AWAKE -> 0 to AuraColors.Amber
                SleepStageType.REM -> 1 to AuraColors.Cyan
                SleepStageType.LIGHT -> 2 to AuraColors.Violet
                SleepStageType.DEEP -> 3 to AuraColors.Teal
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(xCursor, rowIndex * rowHeight + 4.dp.toPx()),
                size = Size((w - 2f).coerceAtLeast(3f), rowHeight - 8.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            xCursor += w
        }
    }
}

@Composable
fun LivePulseWave(
    active: Boolean,
    color: Color = AuraColors.Coral,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(84.dp)
) {
    val transition = rememberInfiniteTransition(label = "pulseWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val path = Path()
        val steps = 120
        for (i in 0..steps) {
            val x = (i / steps.toFloat()) * size.width
            val t = (i / steps.toFloat()) * 4f * PI.toFloat() + if (active) phase else 0f
            val amp = if (active) {
                val beat = sin(t.toDouble()).toFloat()
                val harmonic = sin((t * 2.5f).toDouble()).toFloat() * 0.45f
                (beat + harmonic) * (size.height * 0.28f)
            } else {
                0f
            }
            val y = midY - amp
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = if (active) color else AuraColors.SurfaceBorder,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun MetricRangeBar(
    guide: MetricGuide,
    showLabels: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val trackHeight = 6.dp.toPx()
            val topY = (size.height - trackHeight) / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // Base track
            drawRoundRect(
                color = AuraColors.SurfaceBorder,
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            // Healthy target zone
            val zoneX = (guide.healthyStart.coerceIn(0f, 1f)) * size.width
            val zoneW = ((guide.healthyEnd - guide.healthyStart).coerceIn(0.05f, 1f)) * size.width
            drawRoundRect(
                color = AuraColors.Emerald.copy(alpha = 0.38f),
                topLeft = Offset(zoneX, topY),
                size = Size(zoneW, trackHeight),
                cornerRadius = corner
            )

            // Current reading marker
            if (guide.currentValueText != "--" && guide.currentValueText != "--/--") {
                val markerX = (guide.normalizedPos.coerceIn(0.02f, 0.98f)) * size.width
                val centerY = size.height / 2f
                drawCircle(
                    color = AuraColors.Background,
                    radius = 6.5.dp.toPx(),
                    center = Offset(markerX, centerY)
                )
                drawCircle(
                    color = guide.statusColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(markerX, centerY)
                )
            }
        }
        if (showLabels) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(guide.scaleMinLabel, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                Text("Healthy zone", style = MaterialTheme.typography.labelSmall, color = AuraColors.Emerald.copy(alpha = 0.8f))
                Text(guide.scaleMaxLabel, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
            }
        }
    }
}

@Composable
fun MetricDetailDialog(
    guide: MetricGuide,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.SurfaceElevated,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(guide.title, style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                Text(
                    text = guide.statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = guide.statusColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(guide.statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = guide.currentValueText,
                    style = MaterialTheme.typography.headlineLarge,
                    color = AuraColors.TextPrimary
                )
                MetricRangeBar(guide = guide, showLabels = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AuraColors.Surface)
                        .border(1.dp, AuraColors.SurfaceBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("What it is", style = MaterialTheme.typography.labelMedium, color = AuraColors.Teal)
                    Text(guide.whatItIs, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AuraColors.Surface)
                        .border(1.dp, AuraColors.SurfaceBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Your Reading", style = MaterialTheme.typography.labelMedium, color = guide.statusColor)
                    Text(guide.whatYourReadingMeans, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextPrimary)
                    Text(guide.healthyRange, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it", color = AuraColors.Teal)
            }
        }
    )
}

@Composable
fun DateNavigatorBar(
    selectedDateMs: Long,
    isToday: Boolean,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit
) {
    val label = if (isToday) {
        "Today, " + java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(java.util.Date(selectedDateMs))
    } else {
        java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault()).format(java.util.Date(selectedDateMs))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AuraColors.Surface)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevDay) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day", tint = AuraColors.TextPrimary)
        }
        TextButton(onClick = onJumpToday) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
        }
        IconButton(onClick = onNextDay, enabled = !isToday) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Next day",
                tint = if (isToday) AuraColors.TextMuted else AuraColors.TextPrimary
            )
        }
    }
}
