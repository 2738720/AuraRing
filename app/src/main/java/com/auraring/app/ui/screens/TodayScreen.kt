package com.auraring.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.auraring.app.model.ConnectionState
import com.auraring.app.model.HealthSample
import com.auraring.app.model.LiveActivity
import com.auraring.app.model.MetricEvaluators
import com.auraring.app.model.MetricGuide
import com.auraring.app.model.ReadinessSummary
import com.auraring.app.model.RingSettings
import com.auraring.app.ui.components.DateNavigatorBar
import com.auraring.app.ui.components.MetricDetailDialog
import com.auraring.app.ui.components.MetricRangeBar
import com.auraring.app.ui.components.ScoreRingGauge
import com.auraring.app.ui.components.SparklineChart
import com.auraring.app.ui.theme.AuraColors

@Composable
fun TodayScreen(
    connectionState: ConnectionState,
    selectedDateMs: Long,
    isToday: Boolean,
    readiness: ReadinessSummary,
    activity: LiveActivity,
    heartRate: Int,
    spo2: Int,
    bp: Pair<Int, Int>,
    samples: List<HealthSample>,
    settings: RingSettings,
    measureAllSecondsLeft: Int,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit,
    onSyncNow: () -> Unit,
    onMeasureAllNow: () -> Unit,
    onGoToRing: () -> Unit
) {
    val latestResp = readiness.respRate
    val hrSeries = samples.map { it.heartRate }.filter { it > 0 }
    val stepProgress = (activity.steps.toFloat() / settings.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    var selectedGuide by remember { mutableStateOf<MetricGuide?>(null) }

    val hrGuide = MetricEvaluators.heartRate(heartRate)
    val spo2Guide = MetricEvaluators.spo2(spo2)
    val hrvGuide = MetricEvaluators.hrv(readiness.avgHrv)
    val rhrGuide = MetricEvaluators.restingHeartRate(readiness.restingHr)
    val bpGuide = MetricEvaluators.bloodPressure(bp.first, bp.second)
    val respGuide = MetricEvaluators.respiratoryRate(latestResp)
    val vo2Guide = MetricEvaluators.vo2Max(readiness.vo2Max)
    val stressGuide = MetricEvaluators.stressIndex(readiness.stressScore)
    val mapGuide = MetricEvaluators.mapPressure(readiness.mapMmHg, readiness.pulsePressure)

    selectedGuide?.let { guide ->
        MetricDetailDialog(guide = guide, onDismiss = { selectedGuide = null })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DateNavigatorBar(
                selectedDateMs = selectedDateMs,
                isToday = isToday,
                onPrevDay = onPrevDay,
                onNextDay = onNextDay,
                onJumpToday = onJumpToday
            )
        }

        // 1. Expressive M3 Hero Readiness Surface
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DAILY READINESS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (readiness.score > 0) readiness.label
                                else if (connectionState == ConnectionState.READY) "Ring Ready" else "Not Connected",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    readiness.restingHr > 0 && readiness.avgHrv > 0 ->
                                        "Resting HR ${readiness.restingHr} bpm · HRV ${readiness.avgHrv} ms"
                                    readiness.restingHr > 0 ->
                                        "Resting HR ${readiness.restingHr} bpm"
                                    connectionState == ConnectionState.READY ->
                                        "Tap Measure All or wear ring to build baseline"
                                    else ->
                                        "Pair your smart ring in the Ring tab"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        ScoreRingGauge(score = readiness.score, label = "Score", size = 110.dp)
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (connectionState == ConnectionState.READY) {
                            FilledTonalButton(
                                onClick = onSyncNow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync")
                            }
                            Button(
                                onClick = onMeasureAllNow,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(46.dp),
                                shape = CircleShape
                            ) {
                                if (measureAllSecondsLeft > 0) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Measuring (${measureAllSecondsLeft}s)")
                                } else {
                                    Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Measure All")
                                }
                            }
                        } else {
                            Button(
                                onClick = onGoToRing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.Bluetooth, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Connect Smart Ring")
                            }
                        }
                    }
                }
            }
        }

        // 2. Daily Movement Card
        item {
            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.DirectionsWalk,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Activity", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${(stepProgress * 100).toInt()}% of daily ${settings.stepGoal} goal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "${activity.steps}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { stepProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )
                Spacer(Modifier.height(12.dp))
                val distText = if (settings.metricUnits) {
                    String.format("%.2f km", activity.distanceMeters / 1000f)
                } else {
                    String.format("%.2f mi", activity.distanceMeters / 1609.34f)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip(label = "${activity.caloriesKcal} kcal burned", modifier = Modifier.weight(1f))
                    StatChip(label = distText, modifier = Modifier.weight(1f))
                }
            }
        }

        // 3. Vitals Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Vitals & Sensors", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("Tap any tile for guide", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 4. M3 2-Column Vitals Bento Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VitalTile(
                        title = "Heart Rate",
                        icon = Icons.Rounded.Favorite,
                        iconTint = AuraColors.Coral,
                        value = if (heartRate > 0) "$heartRate" else "--",
                        unit = "bpm",
                        guide = hrGuide,
                        onClick = { selectedGuide = hrGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Blood Oxygen",
                        icon = Icons.Rounded.WaterDrop,
                        iconTint = AuraColors.Cyan,
                        value = if (spo2 > 0) "$spo2" else "--",
                        unit = "%",
                        guide = spo2Guide,
                        onClick = { selectedGuide = spo2Guide },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VitalTile(
                        title = "HRV",
                        icon = Icons.Rounded.Timeline,
                        iconTint = AuraColors.Violet,
                        value = if (readiness.avgHrv > 0) "${readiness.avgHrv}" else "--",
                        unit = "ms",
                        guide = hrvGuide,
                        onClick = { selectedGuide = hrvGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Resting HR",
                        icon = Icons.Rounded.Bedtime,
                        iconTint = AuraColors.Amber,
                        value = if (readiness.restingHr > 0) "${readiness.restingHr}" else "--",
                        unit = "bpm",
                        guide = rhrGuide,
                        onClick = { selectedGuide = rhrGuide },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VitalTile(
                        title = "Blood Pressure",
                        icon = Icons.Rounded.MonitorHeart,
                        iconTint = AuraColors.Teal,
                        value = if (bp.first > 0) "${bp.first}/${bp.second}" else "--/--",
                        unit = "mmHg",
                        guide = bpGuide,
                        onClick = { selectedGuide = bpGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Resp. Rate",
                        icon = Icons.Rounded.Air,
                        iconTint = AuraColors.Emerald,
                        value = if (latestResp > 0) "$latestResp" else "--",
                        unit = "br/m",
                        guide = respGuide,
                        onClick = { selectedGuide = respGuide },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 5. Physiology & Recovery Grouped List Card
        item {
            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                Text("Physiology & Recovery", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(6.dp))
                AdvancedMetricRow(
                    label = "VO2 Max (Est.)",
                    value = if (readiness.vo2Max > 0f) String.format("%.1f mL/kg", readiness.vo2Max) else "--",
                    guide = vo2Guide,
                    onClick = { selectedGuide = vo2Guide }
                )
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                AdvancedMetricRow(
                    label = "Autonomic Stress",
                    value = if (readiness.stressScore > 0) "${readiness.stressScore}/100" else "--",
                    guide = stressGuide,
                    onClick = { selectedGuide = stressGuide }
                )
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                AdvancedMetricRow(
                    label = "MAP / Pulse Pressure",
                    value = if (readiness.mapMmHg > 0) "${readiness.mapMmHg} / ${readiness.pulsePressure} mmHg" else "--",
                    guide = mapGuide,
                    onClick = { selectedGuide = mapGuide }
                )
            }
        }

        if (hrSeries.size >= 2) {
            item {
                AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("24h Heart Rate Trend", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                "${hrSeries.min()}–${hrSeries.max()} bpm",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SparklineChart(values = hrSeries, lineColor = AuraColors.Coral)
                }
            }
        }
    }
}

@Composable
fun AuraCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    cornerRadius: Dp = 24.dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun StatChip(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun VitalTile(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    value: String,
    unit: String,
    guide: MetricGuide,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = if (guide.statusLabel == "No Data") MaterialTheme.colorScheme.onSurfaceVariant else guide.statusColor
    Surface(
        modifier = modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = 0.14f))
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = guide.statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            MetricRangeBar(guide = guide)
        }
    }
}

@Composable
private fun AdvancedMetricRow(
    label: String,
    value: String,
    guide: MetricGuide,
    onClick: () -> Unit
) {
    val statusColor = if (guide.statusLabel == "No Data") MaterialTheme.colorScheme.onSurfaceVariant else guide.statusColor
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(guide.statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
            }
        }
        Spacer(Modifier.height(6.dp))
        MetricRangeBar(guide = guide)
    }
}
