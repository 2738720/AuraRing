package com.auraring.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.auraring.app.model.HealthSample
import com.auraring.app.model.LiveActivity
import com.auraring.app.model.ReadinessSummary
import com.auraring.app.model.RingSettings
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
    val tempValue = if (readiness.avgTempC > 0f) {
        if (settings.celsiusTemp) String.format("%.1f°C", readiness.avgTempC)
        else String.format("%.1f°F", readiness.avgTempC * 9f / 5f + 32f)
    } else "--"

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
                        Icon(Icons.Rounded.DirectionsWalk, null, tint = AuraColors.Emerald, modifier = Modifier.size(20.dp))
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
                        icon = Icons.Rounded.Favorite,
                        accent = AuraColors.Coral,
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Blood Oxygen",
                        value = if (spo2 > 0) "$spo2" else "--",
                        unit = "% SpO2",
                        icon = Icons.Rounded.Bloodtype,
                        accent = AuraColors.Cyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VitalTile(
                        title = "HRV",
                        value = if (readiness.avgHrv > 0) "${readiness.avgHrv}" else "--",
                        unit = "ms",
                        icon = Icons.Rounded.MonitorHeart,
                        accent = AuraColors.Violet,
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Skin Temp",
                        value = tempValue,
                        unit = "baseline",
                        icon = Icons.Rounded.Thermostat,
                        accent = AuraColors.Amber,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VitalTile(
                        title = "Blood Pressure",
                        value = if (bp.first > 0) "${bp.first}/${bp.second}" else "--/--",
                        unit = "mmHg",
                        icon = Icons.Rounded.MonitorHeart,
                        accent = AuraColors.Teal,
                        modifier = Modifier.weight(1f)
                    )
                    VitalTile(
                        title = "Resp. Rate",
                        value = if ((latest?.respiratoryRate ?: 0) > 0) "${latest?.respiratoryRate}" else "--",
                        unit = "br/min",
                        icon = Icons.Rounded.Air,
                        accent = AuraColors.Emerald,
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("VO2 Max (Est.)", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                            Text(
                                text = if (readiness.vo2Max > 0f) String.format("%.1f mL/kg", readiness.vo2Max) else "--",
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraColors.Teal
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Stress Index", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                            Text(
                                text = "${readiness.stressScore}/100 (${readiness.stressLabel})",
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraColors.Violet
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MAP / Pulse Pressure", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                            Text(
                                text = if (readiness.mapMmHg > 0) "${readiness.mapMmHg} / ${readiness.pulsePressure} mmHg" else "--",
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraColors.Cyan
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sleep Debt", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                            Text(
                                text = if (readiness.sleepDebtMinutes > 0) "${readiness.sleepDebtMinutes} min" else "0 min",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (readiness.sleepDebtMinutes > 45) AuraColors.Amber else AuraColors.Emerald
                            )
                        }
                    }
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
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    AuraCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = AuraColors.TextPrimary)
            Spacer(Modifier.width(5.dp))
            Text(unit, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted, modifier = Modifier.padding(bottom = 3.dp))
        }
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
