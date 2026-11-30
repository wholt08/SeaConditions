package dev.billy.seaconditions.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.billy.seaconditions.MainActivity
import dev.billy.seaconditions.R
import dev.billy.seaconditions.data.OpenMeteoClient
import dev.billy.seaconditions.data.PrefsRepository
import dev.billy.seaconditions.data.Rating
import dev.billy.seaconditions.domain.ConditionsEngine
import dev.billy.seaconditions.widget.SeaConditionsWidget
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

class ForecastCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val forceTest = inputData.getBoolean(KEY_FORCE_TEST, false)
        return try {
            val prefs = PrefsRepository(applicationContext).prefsFlow.first()
            val days = OpenMeteoClient().fetchSevenDayForecast()
            val data = ConditionsEngine.evaluate(days, prefs)

            // Always keep home screen widget fresh
            SeaConditionsWidget.updateAll(applicationContext, data)

            val todayDow = LocalDate.now().dayOfWeek.value // 1=Mon .. 7=Sun
            val matchesSchedule = prefs.notifyDayOfWeek == 0 || prefs.notifyDayOfWeek == todayDow
            if (!forceTest && (!prefs.notifyEnabled || !matchesSchedule)) {
                return Result.success()
            }

            val goSurf = if (prefs.notifySurf) {
                data.days.flatMap { it.surfBlocks }.filter { !it.isPast && it.rating == Rating.GO }
            } else emptyList()

            val goSnorkel = if (prefs.notifySnorkel) {
                data.days.flatMap { it.snorkelBlocks }.filter { !it.isPast && it.rating == Rating.GO }
            } else emptyList()

            val title: String
            val body: String

            if (goSurf.isEmpty() && goSnorkel.isEmpty()) {
                val bestSurf = data.topSurf.firstOrNull()
                val bestSnorkel = data.topSnorkel.firstOrNull()
                if (!forceTest && bestSurf?.rating != Rating.FAIR && bestSnorkel?.rating != Rating.FAIR) {
                    return Result.success()
                }
                title = "SeaConditions Weekly Lookahead"
                body = buildString {
                    append("No full GO days yet, best FAIR options: ")
                    if (bestSurf != null && prefs.notifySurf) {
                        append("🏄 ${bestSurf.day.shortDay} ${bestSurf.block.shortName} (${String.format(Locale.US, "%.1f", bestSurf.primaryHeightFt)}ft). ")
                    }
                    if (bestSnorkel != null && prefs.notifySnorkel) {
                        append("🤿 ${bestSnorkel.day.shortDay} ${bestSnorkel.block.shortName} (${String.format(Locale.US, "%.1f", bestSnorkel.primaryHeightFt)}ft).")
                    }
                }
            } else {
                val surfDays = goSurf.map { "${it.day.shortDay} ${it.block.shortName}" }.distinct().take(3)
                val snorkelDays = goSnorkel.map { "${it.day.shortDay} ${it.block.shortName}" }.distinct().take(3)
                title = "Ocean Plan: GO Days Ahead"
                body = buildString {
                    if (surfDays.isNotEmpty()) {
                        val top = goSurf.first()
                        append("🏄 Surf GO: ${surfDays.joinToString(", ")} (best ${String.format(Locale.US, "%.1f", top.primaryHeightFt)}ft @ ${top.periodSec.roundToInt()}s). ")
                    }
                    if (snorkelDays.isNotEmpty()) {
                        append("🤿 Snorkel GO: ${snorkelDays.joinToString(", ")}.")
                    }
                }
            }

            postNotification(title, body)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun postNotification(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Weekly Surf & Snorkel Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Scheduled surf and snorkel planning alerts"
        }
        mgr.createNotificationChannel(channel)

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "sea_conditions_planner"
        const val NOTIFICATION_ID = 7001
        const val KEY_FORCE_TEST = "force_test"
    }
}
