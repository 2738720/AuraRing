# Keep Kotlin metadata & Compose rules
-keepattributes *Annotation*

# Keep WorkManager worker constructor for R8 release builds
-keep class com.auraring.app.background.RingBackgroundWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
