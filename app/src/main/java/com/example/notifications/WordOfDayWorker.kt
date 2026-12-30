package com.example.notifications

import android.content.Context
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.QaamuusApplication
import com.example.widget.QaamuusGlanceWidget
import java.util.concurrent.TimeUnit

class WordOfDayWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as QaamuusApplication
        val prefs = app.preferencesRepository.getSnapshot()
        val word = app.repository.getOrPickWordOfDay() ?: return Result.success()
        QaamuusGlanceWidget.updateAllWidgets(applicationContext)

        if (prefs.dailyNotificationEnabled) {
            WordOfDayNotifier.showWordOfDayNotification(applicationContext, word)
        }
        return Result.success()
    }
}

object WordOfDayScheduler {
    private const val WORK_NAME = "qaamuus_daily_wotd"

    private fun getWorkManagerSafely(context: Context): WorkManager? {
        val appContext = context.applicationContext
        return runCatching {
            if (!WorkManager.isInitialized()) {
                val config = (appContext as? Configuration.Provider)?.workManagerConfiguration
                    ?: Configuration.Builder().build()
                WorkManager.initialize(appContext, config)
            }
            WorkManager.getInstance(appContext)
        }.getOrNull()
    }

    fun scheduleDaily(context: Context) {
        val manager = getWorkManagerSafely(context) ?: return
        val request = PeriodicWorkRequestBuilder<WordOfDayWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(12, TimeUnit.HOURS)
            .build()

        manager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelDaily(context: Context) {
        getWorkManagerSafely(context)?.cancelUniqueWork(WORK_NAME)
    }
}
