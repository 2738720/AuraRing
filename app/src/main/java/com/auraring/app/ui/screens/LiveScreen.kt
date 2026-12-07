package com.auraring.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val sports = listOf("Running", "Walking", "Cycling", "Yoga")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Optical Pulse Check Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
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
                                    .background(AuraColors.Coral.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Rounded.Favorite, null, tint = AuraColors.Coral, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Live Pulse Check", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    if (isMeasuring) "Optical sensor active on ring" else "Continuous green LED PPG stream",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (spo2 > 0) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "SpO2 $spo2%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = if (heartRate > 0) "$heartRate" else "--",
                            style = MaterialTheme.typography.displaySmall,
                            color = AuraColors.Coral
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "bpm",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    LivePulseWave(active = isMeasuring)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onToggleMeasure,
                        enabled = canControlRing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMeasuring) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentColor = if (isMeasuring) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(if (isMeasuring) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isMeasuring) "Stop Live Measurement" else "Start Live Heart Rate")
                    }
                }
            }
        }

        // 2. M3 Workout Mode Card with Segmented Buttons
        item {
            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.DirectionsRun,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Workout Session", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }

                Spacer(Modifier.height(14.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    sports.forEachIndexed { idx, sport ->
                        SegmentedButton(
                            selected = selectedSport == sport,
                            onClick = { onSelectSport(sport) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = sports.size),
                            label = { Text(sport, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                val mm = workoutSeconds / 60
                val ss = workoutSeconds % 60
                Text(
                    text = String.format("%02d:%02d", mm, ss),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (isWorkoutActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onToggleWorkout,
                    enabled = canControlRing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = CircleShape
                ) {
                    Icon(if (isWorkoutActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isWorkoutActive) "End $selectedSport" else "Start $selectedSport")
                }
            }
        }

        // 3. Guided Breathing Card with Animated Circle
        item {
            val targetScale = when {
                !isBreathingActive -> 0.55f
                breathingPhase == "Inhale" -> 1.0f
                breathingPhase == "Hold" -> 0.96f
                else -> 0.55f
            }
            val breathScale by animateFloatAsState(
                targetValue = targetScale,
                animationSpec = tween(durationMillis = 900),
                label = "breathCircle"
            )

            AuraCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, cornerRadius = 24.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                        ) {
                            Icon(
                                Icons.Rounded.SelfImprovement,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("4-7-8 Guided Breathing", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Lower resting heart rate & calm autonomic stress",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size((54 * breathScale).dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f))
                        )
                        Text(
                            text = if (isBreathingActive) "${breathingCountdown}s" else "4·7·8",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBreathingActive) "$breathingPhase (${breathingCountdown}s)" else "Ready when you are",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    FilledTonalButton(
                        onClick = onToggleBreathing,
                        shape = CircleShape
                    ) {
                        Text(if (isBreathingActive) "Stop" else "Begin")
                    }
                }
            }
        }
    }
}
