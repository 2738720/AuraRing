package com.auraring.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auraring.app.model.ConnectionState
import com.auraring.app.ui.components.LivePulseWave
import com.auraring.app.ui.theme.AuraColors

@Composable
fun LiveScreen(
    connectionState: ConnectionState,
    demoMode: Boolean,
    heartRate: Int,
    spo2: Int,
    isMeasuring: Boolean,
    isWorkoutActive: Boolean,
    workoutSeconds: Int,
    selectedSport: String,
    isBreathingActive: Boolean,
    breathingPhase: String,
    breathingCountdown: Int,
    onToggleMeasure: () -> Unit,
    onSelectSport: (String) -> Unit,
    onToggleWorkout: () -> Unit,
    onToggleBreathing: () -> Unit
) {
    val canControlRing = connectionState == ConnectionState.READY || demoMode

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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Favorite, null, tint = AuraColors.Coral, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Live Pulse Check", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                    }
                    Text(
                        text = if (heartRate > 0) "$heartRate bpm • ${if (spo2 > 0) "$spo2%" else "--"}" else "-- bpm",
                        style = MaterialTheme.typography.titleMedium,
                        color = AuraColors.Coral
                    )
                }
                Spacer(Modifier.height(10.dp))
                LivePulseWave(active = isMeasuring)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onToggleMeasure,
                    enabled = canControlRing,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMeasuring) AuraColors.Coral else AuraColors.Teal,
                        contentColor = AuraColors.Background
                    )
                ) {
                    Icon(if (isMeasuring) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isMeasuring) "Stop Live Measurement" else "Start Live Heart Rate")
                }
            }
        }

        item {
            AuraCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DirectionsRun, null, tint = AuraColors.Cyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Workout Session", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Running", "Walking", "Cycling", "Yoga").forEach { sport ->
                        FilterChip(
                            selected = selectedSport == sport,
                            onClick = { onSelectSport(sport) },
                            label = { Text(sport, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.Cyan.copy(alpha = 0.22f),
                                selectedLabelColor = AuraColors.Cyan
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val mm = workoutSeconds / 60
                val ss = workoutSeconds % 60
                Text(
                    text = String.format("%02d:%02d", mm, ss),
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (isWorkoutActive) AuraColors.Cyan else AuraColors.TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onToggleWorkout,
                    enabled = canControlRing,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWorkoutActive) AuraColors.Coral else AuraColors.Cyan,
                        contentColor = AuraColors.Background
                    )
                ) {
                    Icon(if (isWorkoutActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isWorkoutActive) "End $selectedSport" else "Start $selectedSport")
                }
            }
        }

        item {
            AuraCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SelfImprovement, null, tint = AuraColors.Violet, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("4-7-8 Guided Breathing", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Lower resting heart rate and boost HRV with paced breathing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraColors.TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBreathingActive) "$breathingPhase (${breathingCountdown}s)" else "Ready",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AuraColors.Violet
                    )
                    Button(
                        onClick = onToggleBreathing,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBreathingActive) AuraColors.SurfaceElevated else AuraColors.Violet,
                            contentColor = if (isBreathingActive) AuraColors.TextPrimary else AuraColors.Background
                        )
                    ) {
                        Text(if (isBreathingActive) "Stop" else "Begin")
                    }
                }
            }
        }
    }
}
