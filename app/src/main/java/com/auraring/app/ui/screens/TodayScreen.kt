package com.auraring.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timeline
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DAILY READINESS", style = MaterialTheme.typography.labelSmall, color = AuraColors.Teal)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = readiness.label,
                            style = MaterialTheme.typography.headlineMedium,
                            color = AuraColors.TextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (readiness.restingHr > 0)
                                "Resting HR ${readiness.restingHr} bpm • HRV ${readiness.avgHrv} ms"
                            else "Pair your ring or try Demo Mode in Ring tab",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraColors.TextSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap any metric card for plain-English guide",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraColors.TextMuted
                        )
                    }
                    ScoreRingGauge(score = readiness.score, label = "Readiness", size = 128.dp)
                }
            }
        }

        item {
            AuraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, tint = AuraColors.Emerald, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Daily Activity", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    }
                    Text(
                        "${activity.steps} / ${settings.stepGoal} steps",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.Emerald
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { stepProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = AuraColors.Emerald,
                    trackColor = AuraColors.SurfaceBorder
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val distText = if (settings.metricUnits) {
                        String.format("%.2f km", activity.distanceMeters / 1000f)
                    } else {
                        String.format("%.2f mi", activity.distanceMeters / 1609.34f)
                    }
                    MetricChip(Icons.Rounded.LocalFireDepartment, "${activity.caloriesKcal} kcal", "Burned", AuraColors.Amber)
                    MetricChip(Icons.Rounded.Timeline, distText, "Distance", AuraColors.Cyan)
                }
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
                        icon = Icons.Rounded.Favorite,
                        accent = AuraColors.Coral,
                        onClick = { selectedGuide = hrGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Blood Oxygen",
                        value = if (spo2 > 0) "$spo2" else "--",
                        unit = "% SpO2",
                        guide = spo2Guide,
                        icon = Icons.Rounded.Bloodtype,
                        accent = AuraColors.Cyan,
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
                        icon = Icons.Rounded.MonitorHeart,
                        accent = AuraColors.Violet,
                        onClick = { selectedGuide = hrvGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Skin Temp",
                        value = tempGuide.currentValueText,
                        unit = "",
                        guide = tempGuide,
                        icon = Icons.Rounded.Thermostat,
                        accent = AuraColors.Amber,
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
                        icon = Icons.Rounded.MonitorHeart,
                        accent = AuraColors.Teal,
                        onClick = { selectedGuide = bpGuide },
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Resp. Rate",
                        value = if ((latest?.respiratoryRate ?: 0) > 0) "${latest?.respiratoryRate}" else "--",
                        unit = "br/min",
                        guide = respGuide,
                        icon = Icons.Rounded.Air,
                        accent = AuraColors.Emerald,
                        onClick = { selectedGuide = respGuide },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (readiness.vo2Max > 0f || readiness.mapMmHg > 0) {
            item {
                AuraCard {
                    Text("Advanced Biometrics", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    Spacer(Modifier.height(10.dp))
                    AdvancedMetricRow(
                        label = "VO2 Max (Est.)",
                        value = if (readiness.vo2Max > 0f) String.format("%.1f mL/kg", readiness.vo2Max) else "--",
                        guide = vo2Guide,
                        onClick = { selectedGuide = vo2Guide }
                    )
                    Spacer(Modifier.height(10.dp))
                    AdvancedMetricRow(
                        label = "Autonomic Stress",
                        value = "${readiness.stressScore}/100",
                        guide = stressGuide,
                        onClick = { selectedGuide = stressGuide }
                    )
                    Spacer(Modifier.height(10.dp))
                    AdvancedMetricRow(
                        label = "MAP / Pulse Pressure",
                        value = if (readiness.mapMmHg > 0) "${readiness.mapMmHg} / ${readiness.pulsePressure} mmHg" else "--",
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
                        Text("24h Heart Rate Trend", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                        Text(
                            "Min ${hrSeries.min()} • Max ${hrSeries.max()} bpm",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    SparklineChart(values = hrSeries, lineColor = AuraColors.Coral)
                }
            }
        }

        if (readiness.insights.isNotEmpty()) {
            item {
                AuraCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = AuraColors.Teal, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Biometric Insights", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    readiness.insights.forEach { tip ->
                        Text(
                            text = "• $tip",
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
            .clip(RoundedCornerShape(20.dp))
            .background(AuraColors.Surface)
            .border(1.dp, AuraColors.SurfaceBorder, RoundedCornerShape(20.dp))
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
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AuraCard(modifier = modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
            }
            Icon(Icons.Rounded.Info, null, tint = AuraColors.TextMuted, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = AuraColors.TextPrimary)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        MetricRangeBar(guide = guide)
        Spacer(Modifier.height(3.dp))
        Text(
            text = guide.statusLabel,
            style = MaterialTheme.typography.labelSmall,
            color = guide.statusColor
        )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                Spacer(Modifier.width(5.dp))
                Icon(Icons.Rounded.Info, null, tint = AuraColors.TextMuted, modifier = Modifier.size(14.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(value, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                Text(
                    text = guide.statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = guide.statusColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(guide.statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        MetricRangeBar(guide = guide)
    }
}

@Composable
private fun MetricChip(icon: ImageVector, value: String, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(value, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
        }
    }
}
