package dev.billy.seaconditions.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.billy.seaconditions.data.DashboardData
import dev.billy.seaconditions.data.DayForecast
import dev.billy.seaconditions.data.OpenMeteoClient
import dev.billy.seaconditions.data.PrefsRepository
import dev.billy.seaconditions.data.UserPrefs
import dev.billy.seaconditions.data.WetsuitType
import dev.billy.seaconditions.domain.ConditionsEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class SpotFilter(val label: String) {
    BOTH("Both Spots"),
    SURF("Encinitas Surf"),
    SNORKEL("La Jolla Snorkel")
}

data class DashboardUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val lastUpdated: String? = null,
    val prefs: UserPrefs = UserPrefs(),
    val spotFilter: SpotFilter = SpotFilter.BOTH,
    val data: DashboardData? = null
)

class SeaConditionsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = PrefsRepository(application)
    private val api = OpenMeteoClient()

    private val rawDays = MutableStateFlow<List<DayForecast>?>(null)
    private val isLoading = MutableStateFlow(true)
    private val error = MutableStateFlow<String?>(null)
    private val lastUpdated = MutableStateFlow<String?>(null)
    private val spotFilter = MutableStateFlow(SpotFilter.BOTH)

    val uiState: StateFlow<DashboardUiState> = combine(
        isLoading,
        error,
        lastUpdated,
        prefsRepo.prefsFlow,
        spotFilter,
        rawDays
    ) { values ->
        val loading = values[0] as Boolean
        val err = values[1] as String?
        val updated = values[2] as String?
        @Suppress("UNCHECKED_CAST")
        val prefs = values[3] as UserPrefs
        val filter = values[4] as SpotFilter
        @Suppress("UNCHECKED_CAST")
        val days = values[5] as List<DayForecast>?

        DashboardUiState(
            isLoading = loading,
            error = err,
            lastUpdated = updated,
            prefs = prefs,
            spotFilter = filter,
            data = days?.let { ConditionsEngine.evaluate(it, prefs) }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            isLoading.value = true
            error.value = null
            try {
                val days = api.fetchSevenDayForecast()
                rawDays.value = days
                lastUpdated.value = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
            } catch (e: Exception) {
                error.value = e.message ?: "Unable to fetch Open-Meteo data"
            } finally {
                isLoading.value = false
            }
        }
    }

    fun setSpotFilter(filter: SpotFilter) {
        spotFilter.value = filter
    }

    fun updateWorkStart(hour: Int) {
        viewModelScope.launch {
            prefsRepo.updatePrefs { p ->
                val end = if (p.workEndHour <= hour) minOf(19, hour + 1) else p.workEndHour
                p.copy(workStartHour = hour, workEndHour = end)
            }
        }
    }

    fun updateWorkEnd(hour: Int) {
        viewModelScope.launch {
            prefsRepo.updatePrefs { p ->
                val start = if (p.workStartHour >= hour) maxOf(6, hour - 1) else p.workStartHour
                p.copy(workStartHour = start, workEndHour = hour)
            }
        }
    }

    fun updateWetsuit(suit: WetsuitType) {
        viewModelScope.launch {
            prefsRepo.updatePrefs { it.copy(wetsuit = suit) }
        }
    }

    fun updateSurfMaxWave(ft: Double) {
        viewModelScope.launch {
            prefsRepo.updatePrefs { it.copy(surfMaxWaveFt = ft) }
        }
    }

    fun updateSurfMaxWind(mph: Int) {
        viewModelScope.launch {
            prefsRepo.updatePrefs { it.copy(surfMaxWindMph = mph) }
        }
    }

    fun updateSnorkelMaxSwell(ft: Double) {
        viewModelScope.launch {
            prefsRepo.updatePrefs { it.copy(snorkelMaxSwellFt = ft) }
        }
    }

    fun updateSnorkelMaxWind(mph: Int) {
        viewModelScope.launch {
            prefsRepo.updatePrefs { it.copy(snorkelMaxWindMph = mph) }
        }
    }

    fun resetDefaults() {
        viewModelScope.launch {
            prefsRepo.resetDefaults()
        }
    }
}
