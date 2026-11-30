package dev.billy.seaconditions.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dev.billy.seaconditions.data.UserPrefs
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object NotificationScheduler {
    private const val UNIQUE_WORK_NAME = "sea_conditions_daily_check"

    fun syncSchedule(context: Context, prefs: UserPrefs) {
        val wm = WorkManager.getInstance(context)
        if (!prefs.notifyEnabled) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val now = LocalDateTime.now()
        var target = now.withHour(prefs.notifyHour).withMinute(0).withSecond(0).withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, target).toMinutes().coerceAtLeast(1)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ForecastCheckWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerTestNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<ForecastCheckWorker>()
            .setInputData(workDataOf(ForecastCheckWorker.KEY_FORCE_TEST to true))
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }
}
