package dev.billy.seaconditions.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "seaconditions_prefs")

class PrefsRepository(private val context: Context) {

    private object Keys {
        val WORK_START = intPreferencesKey("work_start")
        val WORK_END = intPreferencesKey("work_end")
        val WETSUIT = stringPreferencesKey("wetsuit")
        val SURF_MAX_WAVE = doublePreferencesKey("surf_max_wave")
        val SURF_MAX_WIND = intPreferencesKey("surf_max_wind")
        val SNORKEL_MAX_SWELL = doublePreferencesKey("snorkel_max_swell")
        val SNORKEL_MAX_WIND = intPreferencesKey("snorkel_max_wind")
        val NOTIFY_ENABLED = booleanPreferencesKey("notify_enabled")
        val NOTIFY_DAY = intPreferencesKey("notify_day_of_week")
        val NOTIFY_HOUR = intPreferencesKey("notify_hour")
        val NOTIFY_SURF = booleanPreferencesKey("notify_surf")
        val NOTIFY_SNORKEL = booleanPreferencesKey("notify_snorkel")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            workStartHour = p[Keys.WORK_START] ?: 8,
            workEndHour = p[Keys.WORK_END] ?: 14,
            wetsuit = WetsuitType.fromId(p[Keys.WETSUIT] ?: WetsuitType.THREE_TWO.id),
            surfMaxWaveFt = p[Keys.SURF_MAX_WAVE] ?: 3.0,
            surfMaxWindMph = p[Keys.SURF_MAX_WIND] ?: 10,
            snorkelMaxSwellFt = p[Keys.SNORKEL_MAX_SWELL] ?: 2.0,
            snorkelMaxWindMph = p[Keys.SNORKEL_MAX_WIND] ?: 8,
            notifyEnabled = p[Keys.NOTIFY_ENABLED] ?: true,
            notifyDayOfWeek = p[Keys.NOTIFY_DAY] ?: 7,
            notifyHour = p[Keys.NOTIFY_HOUR] ?: 18,
            notifySurf = p[Keys.NOTIFY_SURF] ?: true,
            notifySnorkel = p[Keys.NOTIFY_SNORKEL] ?: true
        )
    }

    suspend fun updatePrefs(transform: (UserPrefs) -> UserPrefs) {
        context.dataStore.edit { p ->
            val current = UserPrefs(
                workStartHour = p[Keys.WORK_START] ?: 8,
                workEndHour = p[Keys.WORK_END] ?: 14,
                wetsuit = WetsuitType.fromId(p[Keys.WETSUIT] ?: WetsuitType.THREE_TWO.id),
                surfMaxWaveFt = p[Keys.SURF_MAX_WAVE] ?: 3.0,
                surfMaxWindMph = p[Keys.SURF_MAX_WIND] ?: 10,
                snorkelMaxSwellFt = p[Keys.SNORKEL_MAX_SWELL] ?: 2.0,
                snorkelMaxWindMph = p[Keys.SNORKEL_MAX_WIND] ?: 8,
                notifyEnabled = p[Keys.NOTIFY_ENABLED] ?: true,
                notifyDayOfWeek = p[Keys.NOTIFY_DAY] ?: 7,
                notifyHour = p[Keys.NOTIFY_HOUR] ?: 18,
                notifySurf = p[Keys.NOTIFY_SURF] ?: true,
                notifySnorkel = p[Keys.NOTIFY_SNORKEL] ?: true
            )
            val next = transform(current)
            p[Keys.WORK_START] = next.workStartHour
            p[Keys.WORK_END] = next.workEndHour
            p[Keys.WETSUIT] = next.wetsuit.id
            p[Keys.SURF_MAX_WAVE] = next.surfMaxWaveFt
            p[Keys.SURF_MAX_WIND] = next.surfMaxWindMph
            p[Keys.SNORKEL_MAX_SWELL] = next.snorkelMaxSwellFt
            p[Keys.SNORKEL_MAX_WIND] = next.snorkelMaxWindMph
            p[Keys.NOTIFY_ENABLED] = next.notifyEnabled
            p[Keys.NOTIFY_DAY] = next.notifyDayOfWeek
            p[Keys.NOTIFY_HOUR] = next.notifyHour
            p[Keys.NOTIFY_SURF] = next.notifySurf
            p[Keys.NOTIFY_SNORKEL] = next.notifySnorkel
        }
    }

    suspend fun resetDefaults() {
        updatePrefs { UserPrefs() }
    }
}
