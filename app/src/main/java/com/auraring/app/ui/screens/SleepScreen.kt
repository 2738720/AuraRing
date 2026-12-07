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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.auraring.app.model.HealthSample
import com.auraring.app.model.MetricEvaluators
import com.auraring.app.model.MetricGuide
import com.auraring.app.model.RingSettings
import com.auraring.app.model.SleepSession
import com.auraring.app.model.SleepStageType
import com.auraring.app.ui.components.DateNavigatorBar
import com.auraring.app.ui.components.MetricDetailDialog
import com.auraring.app.ui.components.MetricRangeBar
import com.auraring.app.ui.components.ScoreRingGauge
import com.auraring.app.ui.components.SleepHypnogram
import com.auraring.app.ui.theme.AuraColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SleepScreen(
    selectedDateMs: Long,
    isToday: Boolean,
    sessions: List<SleepSession>,
    samples: List<HealthSample>,
    settings: RingSettings,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit
) {
    val latest = sessions.firstOrNull()
    val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    var selectedGuide by remember { mutableStateOf<MetricGuide?>(null) }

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
            DateNavigatorBar(
                selectedDateMs = selectedDateMs,
                isToday = isToday,
                onPrevDay = onPrevDay,
                onNextDay = onNextDay,
                onJumpToday = onJumpToday
            )
        }

        if (latest == null) {
            item {
                AuraCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Bedtime, null, tint = AuraColors.Violet, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("No Sleep Data Yet", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Wear your ring overnight and sync, or enable Demo Mode in the Ring tab.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraColors.TextSecondary
                        )
                    }
                }
            }
        } else {
            val timeInBedMin = ((latest.endTimeMs - latest.startTimeMs) / 60_000L).toInt().coerceAtLeast(latest.totalMinutes)
            val remMinutes = latest.segments.filter { it.type == SleepStageType.REM }.sumOf { it.durationSec } / 60
            val wasoMinutes = latest.segments.filter { it.type == SleepStageType.AWAKE }.sumOf { it.durationSec } / 60
            val awakenings = latest.segments.count { it.type == SleepStageType.AWAKE }
            val asleepMinutes = (latest.deepMinutes + latest.lightMinutes + remMinutes).coerceAtLeast(1)
            val deepPct = ((latest.deepMinutes.toFloat() / asleepMinutes) * 100f).roundToInt()
            val lightPct = ((latest.lightMinutes.toFloat() / asleepMinutes) * 100f).roundToInt()
            val remPct = ((remMinutes.toFloat() / asleepMinutes) * 100f).roundToInt()
            val sleepDebtMin = ((settings.sleepGoalHours * 60) - asleepMinutes).coerceAtLeast(0)

            val effGuide = MetricEvaluators.sleepEfficiency(latest.efficiencyPercent)
            val deepGuide = MetricEvaluators.deepSleepPct(deepPct, latest.deepMinutes)
            val wasoGuide = MetricEvaluators.waso(wasoMinutes)

            // Match HealthSamples strictly inside the sleep window
            val overnightSamples = samples.filter { it.timestampMs in latest.startTimeMs..latest.endTimeMs }
            val nightHrs = overnightSamples.map { it.heartRate }.filter { it in 35..180 }
            val nightHrvs = overnightSamples.map { it.hrv }.filter { it > 0 }
            val nightSpo2s = overnightSamples.map { it.spo2 }.filter { it in 80..100 }
            val nightResps = overnightSamples.map { it.respiratoryRate }.filter { it in 6..35 }
            val nightTemps = overnightSamples.map { it.temperatureC }.filter { it in 30f..42f }

            item {
                AuraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("LAST NIGHT'S SLEEP", style = MaterialTheme.typography.labelSmall, color = AuraColors.Violet)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatDuration(asleepMinutes),
                                style = MaterialTheme.typography.headlineLarge,
                                color = AuraColors.TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${timeFmt.format(Date(latest.startTimeMs))} → ${timeFmt.format(Date(latest.endTimeMs))}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AuraColors.TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "In bed ${formatDuration(timeInBedMin)} • Debt ${sleepDebtMin}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sleepDebtMin > 45) AuraColors.Amber else AuraColors.Teal
                            )
                        }
                        ScoreRingGauge(
                            score = latest.sleepScore,
                            label = "Sleep",
                            accentStart = AuraColors.Violet,
                            accentEnd = AuraColors.Cyan,
                            size = 128.dp
                        )
                    }
                }
            }

            item {
                AuraCard {
                    Text("Sleep Stages Timeline", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    Spacer(Modifier.height(10.dp))
                    SleepHypnogram(segments = latest.segments)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StageLegend("Deep", "${formatDuration(latest.deepMinutes)} ($deepPct%)", AuraColors.Teal)
                        StageLegend("Light", "${formatDuration(latest.lightMinutes)} ($lightPct%)", AuraColors.Violet)
                        StageLegend("REM", "${formatDuration(remMinutes)} ($remPct%)", AuraColors.Cyan)
                        StageLegend("Awake", "${wasoMinutes}m (${awakenings}x)", AuraColors.Amber)
                    }
                }
            }

            item {
                AuraCard {
                    Text("Sleep Architecture & Quality", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap any metric for plain-English guide & healthy range", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
                    Spacer(Modifier.height(10.dp))
                    SleepMetricRow(
                        label = "Sleep Efficiency",
                        value = "${latest.efficiencyPercent}%",
                        guide = effGuide,
                        onClick = { selectedGuide = effGuide }
                    )
                    Spacer(Modifier.height(8.dp))
                    SleepMetricRow(
                        label = "Deep Sleep Share",
                        value = "$deepPct% (${latest.deepMinutes}m)",
                        guide = deepGuide,
                        onClick = { selectedGuide = deepGuide }
                    )
                    Spacer(Modifier.height(8.dp))
                    SleepMetricRow(
                        label = "Wake After Sleep Onset (WASO)",
                        value = "$wasoMinutes min",
                        guide = wasoGuide,
                        onClick = { selectedGuide = wasoGuide }
                    )
                }
            }

            item {
                AuraCard {
                    Text("Overnight Biometrics", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (overnightSamples.isNotEmpty())
                            "Measured across ${overnightSamples.size} ring samples during sleep"
                        else "No samples recorded inside this sleep window",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraColors.TextMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OvernightStat(
                            label = "Lowest / Avg HR",
                            value = if (nightHrs.isNotEmpty()) "${nightHrs.min()} / ${nightHrs.average().roundToInt()} bpm" else "--"
                        )
                        OvernightStat(
                            label = "Overnight HRV",
                            value = if (nightHrvs.isNotEmpty()) "${nightHrvs.average().roundToInt()} ms" else "--"
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OvernightStat(
                            label = "SpO2 (Avg / Min)",
                            value = if (nightSpo2s.isNotEmpty()) "${nightSpo2s.average().roundToInt()}% / ${nightSpo2s.min()}%" else "--"
                        )
                        OvernightStat(
                            label = "Resp. / Skin Temp",
                            value = buildString {
                                append(if (nightResps.isNotEmpty()) "${nightResps.average().roundToInt()} br/m" else "--")
                                append(" • ")
                                if (nightTemps.isNotEmpty()) {
                                    val t = nightTemps.average().toFloat()
                                    append(if (settings.celsiusTemp) String.format("%.1f°C", t) else String.format("%.1f°F", t * 9f / 5f + 32f))
                                } else append("--")
                            }
                        )
                    }
                }
            }

            if (sessions.size > 1) {
                item {
                    Text("Recent Nights", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextSecondary)
                }
                items(sessions.drop(1)) { s ->
                    AuraCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(dateFmt.format(Date(s.startTimeMs)), style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                                Text(
                                    "${formatDuration(s.totalMinutes)} • Deep ${s.deepMinutes}m • Eff ${s.efficiencyPercent}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraColors.TextSecondary
                                )
                            }
                            Text(
                                "${s.sleepScore}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = AuraColors.Violet
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepMetricRow(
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
private fun OvernightStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextMuted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
    }
}

@Composable
private fun StageLegend(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = AuraColors.TextSecondary)
        }
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextPrimary)
    }
}

private fun formatDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return "${h}h ${m}m"
}
