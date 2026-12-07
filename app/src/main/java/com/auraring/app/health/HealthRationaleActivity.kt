package com.auraring.app.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auraring.app.ui.theme.AuraColors
import com.auraring.app.ui.theme.AuraRingTheme

class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AuraRingTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AuraColors.Background)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "AuraRing & Health Connect",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AuraColors.TextPrimary
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "AuraRing writes your ring's sleep sessions (with Deep, Light, REM, and Awake stages), steps, distance, calories, heart rate, HRV, SpO2, blood pressure, respiratory rate, and finger temperature directly to Health Connect on your device.\n\nAuraRing does not have internet permission and never uploads your health data to external servers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraColors.TextSecondary
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { finish() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuraColors.Teal,
                            contentColor = AuraColors.Background
                        )
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
