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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val latestResp = samples.lastOrNull { it.respiratoryRate in 5..60 }?.respiratoryRate ?: 0
    val hrSeries = samples.map { it.heartRate }.filter { it > 0 }
    val stepProgress = (activity.steps.toFloat() / settings.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    var selectedGuide by remember { mutableStateOf<MetricGuide?>(null) }

    val hrGuide = MetricEvaluators.heartRate(heartRate)
    val spo2Guide = MetricEvaluators.spo2(spo2)
    val hrvGuide = MetricEvaluators.hrv(readiness.avgHrv)
    val tempGuide = MetricEvaluators.skinTemp(readiness.avgTempC, settings.celsiusTemp)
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
            .background(AuraColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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

        // 1. Material 3 Hero Readiness Card
        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Readiness",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (readiness.score > 0) readiness.label
                            else if (connectionState == ConnectionState.READY) "Ring Ready" else "Not Connected",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when {
                                readiness.restingHr > 0 && readiness.avgHrv > 0 -> "Resting HR ${readiness.restingHr} bpm · HRV ${readiness.avgHrv} ms"
                                readiness.restingHr > 0 -> "Resting HR ${readiness.restingHr} bpm"
                                connectionState == ConnectionState.READY -> "Tap Measure All or wear ring to build baseline"
                                else -> "Pair your ring to start tracking"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ScoreRingGauge(score = readiness.score, label = "Score", size = 104.dp)
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (connectionState == ConnectionState.READY) {
                        FilledTonalButton(
                            onClick = onSyncNow,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Ring")
                        }
                        FilledTonalButton(
                            onClick = onMeasureAllNow,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (measureAllSecondsLeft > 0) "Measuring (${measureAllSecondsLeft}s)" else "Measure All")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onGoToRing,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Bluetooth, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Connect Smart Ring")
                        }
                    }
                }
            }
        }

        // 2. Material 3 Activity Card
        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Steps & Movement", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "${activity.steps} / ${settings.stepGoal}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { stepProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                val distText = if (settings.metricUnits) {
                    String.format("%.2f km", activity.distanceMeters / 1000f)
                } else {
                    String.format("%.2f mi", activity.distanceMeters / 1609.34f)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${activity.caloriesKcal} kcal burned", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(distText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 3. Vitals Grid (2 columns, roomy M3 cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VitalTile(
                        title = "Heart Rate",
                        value = if (heartRate > 0) "$heartRate" else "--",
                        unit = "bpm",
                        guide = hrGuide,
                        onClick = { selectedGuide = hrGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Blood Oxygen",
                        value = if (spo2 > 0) "$spo2" else "--",
                        unit = "%",
                        guide = spo2Guide,
                        onClick = { selectedGuide = spo2Guide },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VitalTile(
                        title = "HRV",
                        value = if (readiness.avgHrv > 0) "${readiness.avgHrv}" else "--",
                        unit = "ms",
                        guide = hrvGuide,
                        onClick = { selectedGuide = hrvGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Skin Temp",
                        value = tempGuide.currentValueText,
                        unit = "",
                        guide = tempGuide,
                        onClick = { selectedGuide = tempGuide },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VitalTile(
                        title = "Blood Pressure",
                        value = if (bp.first > 0) "${bp.first}/${bp.second}" else "--/--",
                        unit = "mmHg",
                        guide = bpGuide,
                        onClick = { selectedGuide = bpGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Resp. Rate",
                        value = if (latestResp > 0) "$latestResp" else "--",
                        unit = "br/m",
                        guide = respGuide,
                        onClick = { selectedGuide = respGuide },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Physiology / Derived Metrics (Always rendered so layout is balanced)
        item {
            AuraCard {
                Text("Physiology & Recovery", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                AdvancedMetricRow(
                    label = "VO2 Max (Est.)",
                    value = if (readiness.vo2Max > 0f) String.format("%.1f mL/kg", readiness.vo2Max) else "--",
                    guide = vo2Guide,
                    onClick = { selectedGuide = vo2Guide }
                )
                HorizontalDivider(thickness = 0.5.dp, color = AuraColors.SurfaceBorder)
                AdvancedMetricRow(
                    label = "Autonomic Stress",
                    value = if (readiness.stressScore > 0) "${readiness.stressScore}/100" else "--",
                    guide = stressGuide,
                    onClick = { selectedGuide = stressGuide }
                )
                HorizontalDivider(thickness = 0.5.dp, color = AuraColors.SurfaceBorder)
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
                AuraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("24h Heart Rate", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${hrSeries.min()}–${hrSeries.max()} bpm",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
    content: @Composable () -> Unit
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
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
private fun VitalTile(
    title: String,
    value: String,
    unit: String,
    guide: MetricGuide,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AuraCard(modifier = modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(guide.statusColor)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        MetricRangeBar(guide = guide)
        Spacer(Modifier.height(4.dp))
        Text(guide.statusLabel, style = MaterialTheme.typography.labelSmall, color = guide.statusColor)
    }
}

@Composable
private fun AdvancedMetricRow(
    label: String,
    value: String,
    guide: MetricGuide,
    onClick: () -> Unit
) {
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
                Text(guide.statusLabel, style = MaterialTheme.typography.labelSmall, color = guide.statusColor)
            }
        }
        Spacer(Modifier.height(6.dp))
        MetricRangeBar(guide = guide)
    }
}
