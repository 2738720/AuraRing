package com.auraring.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.auraring.app.model.SleepSession
import com.auraring.app.ui.components.ScoreRingGauge
import com.auraring.app.ui.components.SleepHypnogram
import com.auraring.app.ui.theme.AuraColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SleepScreen(sessions: List<SleepSession>) {
    val latest = sessions.firstOrNull()
    val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AuraColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                                text = formatDuration(latest.totalMinutes),
                                style = MaterialTheme.typography.headlineLarge,
                                color = AuraColors.TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${timeFmt.format(Date(latest.startTimeMs))} → ${timeFmt.format(Date(latest.endTimeMs))}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AuraColors.TextSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Efficiency ${latest.efficiencyPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraColors.Teal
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
                        StageLegend("Deep", formatDuration(latest.deepMinutes), AuraColors.Teal)
                        StageLegend("Light", formatDuration(latest.lightMinutes), AuraColors.Violet)
                        StageLegend("REM", "${latest.segments.count { it.type.name == "REM" }} cycles", AuraColors.Cyan)
                        StageLegend("Awake", "${latest.segments.count { it.type.name == "AWAKE" }}x", AuraColors.Amber)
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
                                    "${formatDuration(s.totalMinutes)} • Deep ${s.deepMinutes}m • Light ${s.lightMinutes}m",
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
