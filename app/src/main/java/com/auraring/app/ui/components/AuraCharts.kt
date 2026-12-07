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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auraring.app.model.MetricGuide
import com.auraring.app.model.SleepSegment
import com.auraring.app.model.SleepStageType
import com.auraring.app.ui.theme.AuraColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ScoreRingGauge(
    score: Int,
    label: String,
    accentStart: Color = MaterialTheme.colorScheme.primary,
    accentEnd: Color = MaterialTheme.colorScheme.tertiary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    size: Dp = 128.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 850),
        label = "scoreProgress"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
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
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
        .height(116.dp)
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = (values.minOrNull() ?: 40).toFloat() - 5f
        val maxVal = ((values.maxOrNull() ?: 120).toFloat() + 5f).coerceAtLeast(minVal + 10f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        // Subtle M3 horizontal guide lines
        for (i in 1..2) {
            val y = size.height * (i / 3f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }

        val points = values.mapIndexed { idx, v ->
            val x = idx * stepX
            val norm = (v - minVal) / (maxVal - minVal)
            val y = size.height - (norm * size.height * 0.82f) - (size.height * 0.09f)
            Offset(x, y)
        }

        val linePath = Path().apply { moveTo(points.first().x, points.first().y) }
        val fillPath = Path().apply {
            moveTo(points.first().x, size.height)
            lineTo(points.first().x, points.first().y)
        }
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val midX = (prev.x + cur.x) / 2f
            linePath.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            fillPath.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
        }
        fillPath.lineTo(points.last().x, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SleepHypnogram(
    segments: List<SleepSegment>,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(112.dp)
) {
    val rowBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.35f)
    Canvas(modifier = modifier) {
        if (segments.isEmpty()) return@Canvas
        val totalSec = segments.sumOf { it.durationSec.coerceAtLeast(60) }.toFloat().coerceAtLeast(1f)
        var xCursor = 0f
        val rowHeight = size.height / 4f

        for (r in 0..3) {
            drawRoundRect(
                color = rowBg,
                topLeft = Offset(0f, r * rowHeight + 4.dp.toPx()),
                size = Size(size.width, rowHeight - 8.dp.toPx()),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
        }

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
                size = Size((w - 2f).coerceAtLeast(3.5f), rowHeight - 8.dp.toPx()),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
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
        .height(92.dp)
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
    val idleColor = MaterialTheme.colorScheme.outlineVariant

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
                (beat + harmonic) * (size.height * 0.30f)
            } else {
                0f
            }
            val y = midY - amp
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = if (active) color else idleColor,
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
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val markerRingColor = MaterialTheme.colorScheme.surface
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val trackHeight = 6.dp.toPx()
            val topY = (size.height - trackHeight) / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            val zoneX = (guide.healthyStart.coerceIn(0f, 1f)) * size.width
            val zoneW = ((guide.healthyEnd - guide.healthyStart).coerceIn(0.05f, 1f)) * size.width
            drawRoundRect(
                color = AuraColors.Emerald.copy(alpha = 0.40f),
                topLeft = Offset(zoneX, topY),
                size = Size(zoneW, trackHeight),
                cornerRadius = corner
            )

            if (guide.currentValueText != "--" && guide.currentValueText != "--/--") {
                val markerX = (guide.normalizedPos.coerceIn(0.02f, 0.98f)) * size.width
                val centerY = size.height / 2f
                drawCircle(
                    color = markerRingColor,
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
                Text(guide.scaleMinLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Healthy zone", style = MaterialTheme.typography.labelSmall, color = AuraColors.Emerald)
                Text(guide.scaleMaxLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetricDetailDialog(
    guide: MetricGuide,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val badgeColor = if (guide.statusLabel == "No Data") MaterialTheme.colorScheme.onSurfaceVariant else guide.statusColor

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(guide.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Surface(
                    shape = CircleShape,
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = guide.statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Text(
                text = guide.currentValueText,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            MetricRangeBar(guide = guide, showLabels = true)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("What it is", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(guide.whatItIs, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Your Reading", style = MaterialTheme.typography.labelMedium, color = badgeColor)
                    Text(guide.whatYourReadingMeans, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(guide.healthyRange, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = CircleShape
            ) {
                Text("Got it")
            }
        }
    }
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
        "Today · " + SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(selectedDateMs))
    } else {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(selectedDateMs))
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(
                onClick = onPrevDay,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
            }
            TextButton(onClick = onJumpToday) {
                Icon(
                    Icons.Rounded.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text(label, style = MaterialTheme.typography.titleMedium)
            }
            FilledTonalIconButton(
                onClick = onNextDay,
                enabled = !isToday,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
            }
        }
    }
}
