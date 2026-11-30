package dev.billy.seaconditions.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.billy.seaconditions.MainActivity
import dev.billy.seaconditions.R
import dev.billy.seaconditions.data.DashboardData
import dev.billy.seaconditions.data.OpenMeteoClient
import dev.billy.seaconditions.data.PrefsRepository
import dev.billy.seaconditions.domain.ConditionsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class SeaConditionsWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PrefsRepository(context).prefsFlow.first()
                val days = OpenMeteoClient().fetchSevenDayForecast()
                val data = ConditionsEngine.evaluate(days, prefs)
                updateAll(context, data)
            } catch (_: Exception) {
                // Keep existing widget text if offline
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun updateAll(context: Context, data: DashboardData) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SeaConditionsWidget::class.java))
            if (ids.isEmpty()) return

            val surf = data.topSurf.firstOrNull()
            val snorkel = data.topSnorkel.firstOrNull()

            val surfText = if (surf != null) {
                "🏄 [${surf.rating.label}] ${surf.day.label} ${surf.block.shortName} • ${String.format(Locale.US, "%.1f", surf.primaryHeightFt)}ft @ ${surf.periodSec.roundToInt()}s, ${surf.windMph.roundToInt()}mph"
            } else {
                "🏄 Surf: No open windows"
            }

            val snorkelText = if (snorkel != null) {
                "🤿 [${snorkel.rating.label}] ${snorkel.day.label} ${snorkel.block.shortName} • ${String.format(Locale.US, "%.1f", snorkel.primaryHeightFt)}ft, Vis: ${snorkel.visibilityLabel}"
            } else {
                "🤿 Snorkel: No open windows"
            }

            val updated = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
            val launchIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_sea_conditions).apply {
                    setTextViewText(R.id.widget_surf_line, surfText)
                    setTextViewText(R.id.widget_snorkel_line, snorkelText)
                    setTextViewText(R.id.widget_updated, "Updated $updated")
                    setOnClickPendingIntent(R.id.widget_root, pi)
                }
                mgr.updateAppWidget(id, views)
            }
        }
    }
}
