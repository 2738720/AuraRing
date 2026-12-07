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
import com.auraring.app.model.HealthSample
import com.auraring.app.model.LiveActivity
import com.auraring.app.model.MetricEvaluators
import com.auraring.app.model.MetricGuide
import com.auraring.app.model.ReadinessSummary
import com.auraring.app.model.RingSettings
import com.auraring.app.ui.components.MetricDetailDialog
import com.auraring.app.ui.components.MetricRangeBar
import com.auraring.app.ui.components.ScoreRingGauge
import com.auraring.app.ui.components.SparklineChart
import com.auraring.app.ui.theme.AuraColors

@Composable
fun TodayScreen(
    readiness: ReadinessSummary,
    activity: LiveActivity,
    heartRate: Int,
    spo2: Int,
    bp: Pair<Int, Int>,
    samples: List<HealthSample>,
    settings: RingSettings
) {
    val latest = samples.lastOrNull()
    val hrSeries = samples.map { it.heartRate }.filter { it > 0 }
    val stepProgress = (activity.steps.toFloat() / settings.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    var selectedGuide by remember { mutableStateOf<MetricGuide?>(null) }

    val hrGuide = MetricEvaluators.heartRate(heartRate)
    val spo2Guide = MetricEvaluators.spo2(spo2)
    val hrvGuide = MetricEvaluators.hrv(readiness.avgHrv)
    val tempGuide = MetricEvaluators.skinTemp(readiness.avgTempC, settings.celsiusTemp)
    val bpGuide = MetricEvaluators.bloodPressure(bp.first, bp.second)
    val respGuide = MetricEvaluators.respiratoryRate(latest?.respiratoryRate ?: 0)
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
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "READINESS",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraColors.TextMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = readiness.label,
                        style = MaterialTheme.typography.headlineLarge,
                        color = AuraColors.TextPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (readiness.restingHr > 0)
                            "Resting ${readiness.restingHr} bpm · HRV ${readiness.avgHrv} ms"
                        else "Connect your ring in the Ring tab",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraColors.TextSecondary
                    )
                }
                ScoreRingGauge(score = readiness.score, label = "Score", size = 116.dp)
            }
        }

        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text("ACTIVITY", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${activity.steps}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = AuraColors.TextPrimary
                        )
                    }
                    val distText = if (settings.metricUnits) {
                        String.format("%.2f km", activity.distanceMeters / 1000f)
                    } else {
                        String.format("%.2f mi", activity.distanceMeters / 1609.34f)
                    }
                    Text(
                        text = "${activity.caloriesKcal} kcal · $distText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraColors.TextSecondary
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { stepProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = AuraColors.Emerald,
                    trackColor = AuraColors.SurfaceElevated
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${(stepProgress * 100).toInt()}% of ${settings.stepGoal} step goal",
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraColors.TextMuted
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        value = if ((latest?.respiratoryRate ?: 0) > 0) "${latest?.respiratoryRate}" else "--",
                        unit = "br/m",
                        guide = respGuide,
                        onClick = { selectedGuide = respGuide },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (readiness.vo2Max > 0f || readiness.mapMmHg > 0) {
            item {
                AuraCard {
                    Text("PHYSIOLOGY", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                    Spacer(Modifier.height(10.dp))
                    AdvancedMetricRow(
                        label = "VO2 Max (Est.)",
                        value = if (readiness.vo2Max > 0f) String.format("%.1f mL/kg", readiness.vo2Max) else "--",
                        guide = vo2Guide,
                        onClick = { selectedGuide = vo2Guide }
                    )
                    Spacer(Modifier.height(8.dp))
                    AdvancedMetricRow(
                        label = "Autonomic Stress",
                        value = "${readiness.stressScore}/100",
                        guide = stressGuide,
                        onClick = { selectedGuide = stressGuide }
                    )
                    Spacer(Modifier.height(8.dp))
                    AdvancedMetricRow(
                        label = "MAP / Pulse Pressure",
                        value = if (readiness.mapMmHg > 0) "${readiness.mapMmHg} / ${readiness.pulsePressure}" else "--",
                        guide = mapGuide,
                        onClick = { selectedGuide = mapGuide }
                    )
                }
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
                        Text("24H HEART RATE", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                        Text(
                            "${hrSeries.min()}–${hrSeries.max()} bpm",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    SparklineChart(values = hrSeries, lineColor = AuraColors.Coral)
                }
            }
        }

        if (readiness.insights.isNotEmpty() && readiness.restingHr > 0) {
            item {
                AuraCard {
                    Text("SUMMARY", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                    Spacer(Modifier.height(8.dp))
                    readiness.insights.forEach { tip ->
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AuraColors.Surface)
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
            Text(title, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(guide.statusColor)
                )
                Spacer(Modifier.width(4.dp))
                Text(guide.statusLabel, style = MaterialTheme.typography.labelSmall, color = guide.statusColor)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = AuraColors.TextPrimary)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        MetricRangeBar(guide = guide)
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
            .clip(RoundedCornerShape(12.dp))
            .background(AuraColors.SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(value, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                Text(
                    text = guide.statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = guide.statusColor
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        MetricRangeBar(guide = guide)
    }
}
