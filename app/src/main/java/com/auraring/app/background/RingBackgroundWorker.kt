package com.auraring.app.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.auraring.app.AuraRingApplication

class RingBackgroundWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val WORK_NAME = "auraring_periodic_sync"
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as AuraRingApplication
        if (!app.store.isBackgroundAutoMeasureEnabled()) return Result.success()
        app.performBackgroundCycle(triggerOpticalSensors = false)
        return Result.success()
    }
}
