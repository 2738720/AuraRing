package com.auraring.app.model

import androidx.compose.ui.graphics.Color
import com.auraring.app.ui.theme.AuraColors

data class MetricGuide(
    val title: String,
    val currentValueText: String,
    val statusLabel: String,
    val statusColor: Color,
    val normalizedPos: Float,     // 0f..1f marker position on the scale bar
    val healthyStart: Float,      // 0f..1f start of optimal/normal zone
    val healthyEnd: Float,        // 0f..1f end of optimal/normal zone
    val scaleMinLabel: String,
    val scaleMaxLabel: String,
    val whatItIs: String,
    val whatYourReadingMeans: String,
    val healthyRange: String
)

object MetricEvaluators {

    fun heartRate(bpm: Int): MetricGuide {
        val (label, color, advice) = when {
            bpm <= 0 -> Triple("No Data", AuraColors.TextMuted, "Sync your ring or run a live pulse check to measure heart rate.")
            bpm < 50 -> Triple("Low (Athletic)", AuraColors.Cyan, "Below 50 bpm is common in endurance athletes, or may indicate bradycardia if you feel dizzy.")
            bpm in 50..75 -> Triple("Optimal", AuraColors.Emerald, "Your heart is pumping efficiently at a calm, healthy pace.")
            bpm in 76..95 -> Triple("Normal", AuraColors.Teal, "Within normal resting/active range. Light movement, caffeine, or stress can raise it slightly.")
            else -> Triple("Elevated", AuraColors.Amber, "Above 95 bpm at rest can happen from exercise, dehydration, poor sleep, or stress.")
        }
        val pos = ((bpm - 40f) / 100f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Heart Rate",
            currentValueText = if (bpm > 0) "$bpm bpm" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.10f,
            healthyEnd = 0.45f,
            scaleMinLabel = "40",
            scaleMaxLabel = "140 bpm",
            whatItIs = "How many times your heart beats per minute. A lower resting heart rate generally means stronger cardiovascular fitness and better recovery.",
            whatYourReadingMeans = advice,
            healthyRange = "Normal resting adult: 60–100 bpm (Optimal: 50–75 bpm)"
        )
    }

    fun restingHeartRate(bpm: Int): MetricGuide {
        val (label, color, advice) = when {
            bpm <= 0 -> Triple("No Data", AuraColors.TextMuted, "Wear your ring during rest or overnight to establish your resting heart rate.")
            bpm < 48 -> Triple("Athletic", AuraColors.Cyan, "Very low resting heart rate—typical of strong aerobic conditioning, or check if you feel lightheaded.")
            bpm in 48..65 -> Triple("Optimal", AuraColors.Emerald, "Calm, efficient resting cardiovascular load and good overnight recovery.")
            bpm in 66..78 -> Triple("Normal", AuraColors.Teal, "Within healthy adult baseline. Stress, late meals, or warm rooms can raise it slightly.")
            else -> Triple("Elevated", AuraColors.Amber, "Higher than typical resting baseline—often linked to stress, dehydration, poor sleep, or illness.")
        }
        val pos = ((bpm - 40f) / 60f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Resting Heart Rate",
            currentValueText = if (bpm > 0) "$bpm bpm" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.13f,
            healthyEnd = 0.43f,
            scaleMinLabel = "40",
            scaleMaxLabel = "100 bpm",
            whatItIs = "Your lowest sustained heart rate during quiet rest or sleep (lowest 20th percentile of daily readings). One of the clearest daily recovery signals.",
            whatYourReadingMeans = advice,
            healthyRange = "Normal adult: 50–80 bpm (Optimal recovery: 48–65 bpm)"
        )
    }

    fun spo2(spo2: Int): MetricGuide {
        val (label, color, advice) = when {
            spo2 <= 0 -> Triple("No Data", AuraColors.TextMuted, "Sync your ring to read blood oxygen saturation.")
            spo2 >= 95 -> Triple("Optimal", AuraColors.Emerald, "Your blood is carrying plenty of oxygen to your muscles and brain.")
            spo2 in 90..94 -> Triple("Slightly Low", AuraColors.Amber, "90–94% is mildly below normal—can happen at high altitude or if the ring is loose.")
            else -> Triple("Low", AuraColors.Coral, "Below 90% is low. Ensure the ring fits snugly and re-measure; consult a doctor if it persists.")
        }
        val pos = ((spo2 - 85f) / 15f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Blood Oxygen (SpO2)",
            currentValueText = if (spo2 > 0) "$spo2%" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.67f,
            healthyEnd = 1.0f,
            scaleMinLabel = "85%",
            scaleMaxLabel = "100%",
            whatItIs = "The percentage of oxygen-carrying hemoglobin in your blood. Healthy lungs and circulation keep this close to 95–100%.",
            whatYourReadingMeans = advice,
            healthyRange = "Healthy range: 95% – 100%"
        )
    }

    fun hrv(hrvMs: Int): MetricGuide {
        val (label, color, advice) = when {
            hrvMs <= 0 -> Triple("No Data", AuraColors.TextMuted, "Wear your ring overnight to capture Heart Rate Variability.")
            hrvMs >= 55 -> Triple("Optimal", AuraColors.Emerald, "High HRV! Your nervous system is well-recovered and ready for stress or training.")
            hrvMs in 35..54 -> Triple("Normal", AuraColors.Teal, "Balanced recovery. Consistent sleep and hydration help keep HRV steady.")
            else -> Triple("Low", AuraColors.Amber, "Lower HRV can signal fatigue, poor sleep, illness, or high stress. Take it easy today.")
        }
        val pos = ((hrvMs - 15f) / 85f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "HRV (Heart Rate Variability)",
            currentValueText = if (hrvMs > 0) "$hrvMs ms" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.35f,
            healthyEnd = 1.0f,
            scaleMinLabel = "15 ms",
            scaleMaxLabel = "100+ ms",
            whatItIs = "The tiny millisecond variations between each heartbeat. Unlike heart rate, HIGHER HRV is better—it shows your body adapts well to stress.",
            whatYourReadingMeans = advice,
            healthyRange = "Typical healthy adult: 35 – 100+ ms (varies by age)"
        )
    }

    fun skinTemp(tempC: Float, celsius: Boolean): MetricGuide {
        val display = if (tempC > 0f) {
            if (celsius) String.format("%.1f°C", tempC) else String.format("%.1f°F", tempC * 9f / 5f + 32f)
        } else "--"
        val (label, color, advice) = when {
            tempC <= 0f -> Triple("No Data", AuraColors.TextMuted, "Wear your ring for at least 30 minutes to read skin temperature.")
            tempC in 35.5f..37.2f -> Triple("Normal", AuraColors.Emerald, "Your finger skin temperature is right in the normal resting range.")
            tempC > 37.2f -> Triple("Elevated", AuraColors.Amber, "Slightly warm—can reflect a warm room, exercise, or early immune response.")
            else -> Triple("Cool", AuraColors.Cyan, "Cooler peripheral skin temperature—often just a cold room or reduced hand circulation.")
        }
        val pos = ((tempC - 34f) / 5f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Skin Temperature",
            currentValueText = display,
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.30f,
            healthyEnd = 0.64f,
            scaleMinLabel = if (celsius) "34°C" else "93°F",
            scaleMaxLabel = if (celsius) "39°C" else "102°F",
            whatItIs = "Finger skin temperature measured by the ring's thermistor. Note that finger skin temp is naturally ~1°C cooler than oral core temperature.",
            whatYourReadingMeans = advice,
            healthyRange = if (celsius) "Normal finger skin temp: 35.5°C – 37.2°C" else "Normal finger skin temp: 95.9°F – 99.0°F"
        )
    }

    fun bloodPressure(sbp: Int, dbp: Int): MetricGuide {
        val (label, color, advice) = when {
            sbp <= 0 -> Triple("No Data", AuraColors.TextMuted, "Sync your ring to view blood pressure estimates.")
            sbp < 120 && dbp < 80 -> Triple("Optimal", AuraColors.Emerald, "Ideal blood pressure! Gentle on your blood vessels and heart.")
            sbp in 120..129 && dbp < 80 -> Triple("Elevated", AuraColors.Teal, "Slightly above optimal. Regular walks and lower sodium help keep it down.")
            sbp in 130..139 || dbp in 80..89 -> Triple("Stage 1 High", AuraColors.Amber, "Mildly elevated. Compare with a cuff monitor if you track blood pressure closely.")
            else -> Triple("High", AuraColors.Coral, "High reading. Smart rings estimate BP via pulse wave—verify with an arm cuff if concerned.")
        }
        val pos = ((sbp - 85f) / 75f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Blood Pressure",
            currentValueText = if (sbp > 0) "$sbp/$dbp mmHg" else "--/--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.13f,
            healthyEnd = 0.46f,
            scaleMinLabel = "85",
            scaleMaxLabel = "160 SBP",
            whatItIs = "The force of blood pushing against artery walls: Systolic (top, when the heart beats) over Diastolic (bottom, when the heart rests).",
            whatYourReadingMeans = advice,
            healthyRange = "Normal: <120 / <80 mmHg (AHA Guideline)"
        )
    }

    fun respiratoryRate(brpm: Int): MetricGuide {
        val (label, color, advice) = when {
            brpm <= 0 -> Triple("No Data", AuraColors.TextMuted, "Wear your ring during rest/sleep to measure breathing rate.")
            brpm in 12..20 -> Triple("Normal", AuraColors.Emerald, "Steady, relaxed breathing rate.")
            brpm < 12 -> Triple("Slow", AuraColors.Cyan, "Slower than 12 breaths/min—common during deep sleep or meditation.")
            else -> Triple("Fast", AuraColors.Amber, "Above 20 breaths/min at rest can happen after exercise, stress, or fever.")
        }
        val pos = ((brpm - 8f) / 20f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Respiratory Rate",
            currentValueText = if (brpm > 0) "$brpm br/min" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.20f,
            healthyEnd = 0.60f,
            scaleMinLabel = "8",
            scaleMaxLabel = "28 br/m",
            whatItIs = "How many breaths you take per minute, detected from subtle respiratory variations in your pulse wave.",
            whatYourReadingMeans = advice,
            healthyRange = "Normal resting adult: 12 – 20 breaths/min"
        )
    }

    fun vo2Max(vo2: Float): MetricGuide {
        val (label, color, advice) = when {
            vo2 <= 0f -> Triple("No Data", AuraColors.TextMuted, "Needs resting heart rate data and your age in Settings.")
            vo2 >= 48f -> Triple("Excellent", AuraColors.Emerald, "Strong aerobic fitness—your heart and lungs deliver oxygen very efficiently.")
            vo2 >= 38f -> Triple("Good", AuraColors.Teal, "Solid cardiovascular fitness. Brisk cardio 3x/week can push this even higher.")
            vo2 >= 30f -> Triple("Fair", AuraColors.Amber, "Average fitness baseline. Regular walking, cycling, or running improves VO2 Max.")
            else -> Triple("Low", AuraColors.Coral, "Lower aerobic estimate—gradual daily cardio helps build stamina safely.")
        }
        val pos = ((vo2 - 20f) / 50f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "VO2 Max (Estimated)",
            currentValueText = if (vo2 > 0f) String.format("%.1f mL/kg/min", vo2) else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.36f,
            healthyEnd = 0.85f,
            scaleMinLabel = "20",
            scaleMaxLabel = "70+",
            whatItIs = "The maximum amount of oxygen your body can use during intense exercise—the gold-standard indicator of cardio fitness, estimated here from your resting HR & age.",
            whatYourReadingMeans = advice,
            healthyRange = "Good adult range: 38 – 55+ mL/kg/min"
        )
    }

    fun stressIndex(score: Int): MetricGuide {
        val (label, color, advice) = when {
            score <= 0 -> Triple("No Data", AuraColors.TextMuted, "Needs HRV and heart rate data.")
            score < 30 -> Triple("Calm", AuraColors.Emerald, "Very low physiological stress—your body is in rest-and-digest mode.")
            score < 55 -> Triple("Balanced", AuraColors.Teal, "Normal daytime alertness without excessive strain.")
            score < 75 -> Triple("Moderate", AuraColors.Amber, "Mild strain detected. A short break or 4-7-8 breathing can help reset.")
            else -> Triple("High", AuraColors.Coral, "Elevated physical/mental load. Prioritize rest and hydration.")
        }
        val pos = (score / 100f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Autonomic Stress Index",
            currentValueText = if (score > 0) "$score / 100" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.05f,
            healthyEnd = 0.55f,
            scaleMinLabel = "0 Calm",
            scaleMaxLabel = "100 High",
            whatItIs = "A 0–100 measure of physical stress on your nervous system, computed from HRV and how far your current heart rate is above your resting baseline.",
            whatYourReadingMeans = advice,
            healthyRange = "Optimal / Balanced: 5 – 55"
        )
    }

    fun mapPressure(map: Int, pp: Int): MetricGuide {
        val (label, color, advice) = when {
            map <= 0 -> Triple("No Data", AuraColors.TextMuted, "Sync blood pressure readings to calculate MAP.")
            map in 70..100 -> Triple("Normal", AuraColors.Emerald, "Healthy organ perfusion pressure (70–100 mmHg).")
            map < 70 -> Triple("Low", AuraColors.Amber, "Below 70 mmHg—may reflect low blood pressure.")
            else -> Triple("Elevated", AuraColors.Amber, "Above 100 mmHg—tracks with higher blood pressure.")
        }
        val pos = ((map - 50f) / 80f).coerceIn(0f, 1f)
        return MetricGuide(
            title = "Mean Arterial Pressure (MAP)",
            currentValueText = if (map > 0) "$map mmHg (PP $pp)" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = pos,
            healthyStart = 0.25f,
            healthyEnd = 0.625f,
            scaleMinLabel = "50",
            scaleMaxLabel = "130 mmHg",
            whatItIs = "MAP is your average blood pressure across a full heartbeat cycle (DBP + 1/3 of Pulse Pressure). It tells doctors how well blood reaches vital organs.",
            whatYourReadingMeans = advice,
            healthyRange = "Normal MAP: 70 – 100 mmHg • Normal Pulse Pressure: 30 – 50 mmHg"
        )
    }

    fun sleepEfficiency(eff: Int): MetricGuide {
        val (label, color, advice) = when {
            eff <= 0 -> Triple("No Data", AuraColors.TextMuted, "Wear your ring overnight to measure sleep efficiency.")
            eff >= 85 -> Triple("Optimal", AuraColors.Emerald, "85%+ means you spent almost all your time in bed actually asleep.")
            eff in 75..84 -> Triple("Fair", AuraColors.Teal, "Decent sleep, with a few brief awakenings.")
            else -> Triple("Fragmented", AuraColors.Amber, "Below 75% suggests restless sleep or long awake periods in bed.")
        }
        return MetricGuide(
            title = "Sleep Efficiency",
            currentValueText = if (eff > 0) "$eff%" else "--",
            statusLabel = label,
            statusColor = color,
            normalizedPos = (eff / 100f).coerceIn(0f, 1f),
            healthyStart = 0.85f,
            healthyEnd = 1.0f,
            scaleMinLabel = "0%",
            scaleMaxLabel = "100%",
            whatItIs = "The percentage of time in bed that you were actually asleep (Total Sleep Time ÷ Time in Bed × 100).",
            whatYourReadingMeans = advice,
            healthyRange = "Clinical Optimal: ≥ 85%"
        )
    }

    fun deepSleepPct(pct: Int, minutes: Int): MetricGuide {
        val (label, color, advice) = when {
            minutes <= 0 -> Triple("No Data", AuraColors.TextMuted, "No deep sleep recorded yet.")
            pct in 13..30 -> Triple("Optimal", AuraColors.Emerald, "Great slow-wave sleep for muscle repair, immune health, and hormone balance.")
            pct > 30 -> Triple("High Recovery", AuraColors.Teal, "Extra deep sleep—common when catching up on physical fatigue.")
            else -> Triple("Low", AuraColors.Amber, "Below 13% deep sleep. Avoid late alcohol/caffeine and keep your room cool.")
        }
        return MetricGuide(
            title = "Deep Sleep (Slow-Wave)",
            currentValueText = "$pct% (${minutes}m)",
            statusLabel = label,
            statusColor = color,
            normalizedPos = (pct / 40f).coerceIn(0f, 1f),
            healthyStart = 0.32f,
            healthyEnd = 0.65f,
            scaleMinLabel = "0%",
            scaleMaxLabel = "40%+",
            whatItIs = "The deepest, most restorative sleep stage where your heart rate & breathing slow down and your body repairs muscles and clears brain waste.",
            whatYourReadingMeans = advice,
            healthyRange = "Healthy adult share: 13% – 25% of total sleep"
        )
    }

    fun waso(wasoMinutes: Int): MetricGuide {
        val (label, color, advice) = when {
            wasoMinutes <= 20 -> Triple("Optimal", AuraColors.Emerald, "Minimal wake-ups after falling asleep—very solid sleep continuity.")
            wasoMinutes <= 45 -> Triple("Normal", AuraColors.Teal, "A few brief awakenings, which is normal between sleep cycles.")
            else -> Triple("High", AuraColors.Amber, "More than 45 minutes awake during the night. Check room noise, light, or temperature.")
        }
        return MetricGuide(
            title = "WASO (Wake After Sleep Onset)",
            currentValueText = "$wasoMinutes min",
            statusLabel = label,
            statusColor = color,
            normalizedPos = (wasoMinutes / 90f).coerceIn(0f, 1f),
            healthyStart = 0.0f,
            healthyEnd = 0.33f,
            scaleMinLabel = "0m",
            scaleMaxLabel = "90m+",
            whatItIs = "Total minutes spent awake after you first fell asleep until your final wake-up. Lower is better.",
            whatYourReadingMeans = advice,
            healthyRange = "Optimal: < 20–30 minutes per night"
        )
    }
}
