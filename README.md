# AuraRing

A clean, modern, **100% offline** Android companion app for **SmartHealth / YC-protocol smart rings**—written from scratch in Kotlin & Jetpack Compose with **zero trackers, zero ads, zero analytics, and no internet permission**.

## Why AuraRing?
Many budget smart rings ship with bloated companion apps that contain poor translations, intrusive ads, and third-party analytics SDKs. AuraRing implements the BLE GATT protocol cleanly from scratch so you own your biometric data on your own device.

## Features
* **Today & Readiness Dashboard**
  * **Daily Readiness Score (0–100):** Computed locally from resting HR, HRV, SpO2, and sleep quality.
  * **Advanced Biometrics:**
    * **VO2 Max Estimate** (Uth–Sørensen–Overgaard–Pedersen ratio with Tanaka `HR_max`).
    * **Autonomic Stress Index (0–100)** from HRV & resting HR elevation.
    * **Mean Arterial Pressure (MAP)** & **Pulse Pressure (PP)**.
    * **Sleep Debt** vs. your nightly target.
  * **24h Heart Rate Trend** sparkline & local biometric insights.
* **Sleep Analysis**
  * **Sleep Score (0–100)**, sleep efficiency %, and Deep / Light / REM / Awake stage breakdown.
  * **Sleep Hypnogram** timeline and multi-night history.
* **Live Measure, Workouts & Guided Breathing**
  * **Live Pulse Check** with animated PPG waveform.
  * **Workout Mode** (Running, Walking, Cycling, Yoga) synced with the ring.
  * **4-7-8 Guided Breathing** coherence timer.
* **Ring Manager, Backup & Privacy**
  * BLE scanner (highlights SmartHealth/YC rings + option to show all BLE devices), one-tap reconnect, and **Find Ring**.
  * Hardware settings: step goal, sleep goal, auto-monitor interval, left/right hand, metric/imperial, °C/°F, Do Not Disturb, and body profile.
  * **Full JSON Backup & Restore**, **CSV Export**, and **Preview Demo Mode**.
  * **No `INTERNET` permission** in `AndroidManifest.xml`—your health data never leaves your phone.

## BLE Protocol Summary
* **Service UUID:** `be940000-7333-be46-b7ae-689e71722bd5`
* **Write Characteristic:** `be940001-7333-be46-b7ae-689e71722bd5`
* **Notify Characteristic:** `be940003-7333-be46-b7ae-689e71722bd5`
* **Packet Framing:** `[Group (1B)] [Key (1B)] [Length LE (2B)] [Payload...] [CRC-16 LE (2B)]`

## Building from Source
1. Open the project in Android Studio or build via Gradle:
   ```bash
   ./gradlew assembleDebug
   ```
2. Install `app/build/outputs/apk/debug/app-debug.apk` on Android 8.0+ (API 26+).

## Automated Releases
Pushing a version tag (e.g. `git tag v1.0.1 && git push origin v1.0.1`) triggers the GitHub Actions workflow in `.github/workflows/android-release.yml`, which builds the APK and publishes a GitHub Release with generated release notes.
