package dev.billy.seaconditions.data

import java.time.DayOfWeek
import java.time.LocalDate

enum class SpotType { SURF, SNORKEL }

enum class Rating(val label: String, val weight: Int) {
    GO("GO", 3),
    FAIR("FAIR", 2),
    SKIP("SKIP", 1)
}

enum class WetsuitType(
    val id: String,
    val label: String,
    val minComfyF: Double,
    val minBarelyF: Double
) {
    NONE("none", "Boardshorts", 68.0, 65.0),
    TWO_MM("2mm", "2mm Spring", 65.0, 62.0),
    THREE_TWO("3/2", "3/2mm Full", 60.0, 57.0),
    FOUR_THREE("4/3", "4/3mm Full", 55.0, 52.0),
    FOUR_THREE_HOOD("4/3+", "4/3mm + Hood", 51.0, 47.0);

    companion object {
        fun fromId(id: String): WetsuitType = entries.find { it.id == id } ?: THREE_TWO
    }
}

data class UserPrefs(
    val workStartHour: Int = 8,
    val workEndHour: Int = 14,
    val wetsuit: WetsuitType = WetsuitType.THREE_TWO,
    val surfMaxWaveFt: Double = 3.0,
    val surfMaxWindMph: Int = 10,
    val snorkelMaxSwellFt: Double = 2.0,
    val snorkelMaxWindMph: Int = 8,
    val notifyEnabled: Boolean = true,
    val notifyDayOfWeek: Int = 7, // 7 = Sunday, 0 = Every day
    val notifyHour: Int = 18,     // 6:00 PM
    val notifySurf: Boolean = true,
    val notifySnorkel: Boolean = true
)

data class SpotHourData(
    val waveFt: Double,
    val swellFt: Double,
    val periodSec: Double,
    val tideFt: Double,
    val waterTempF: Double,
    val windMph: Double,
    val precipIn: Double,
    val airTempF: Double,
    val weatherCode: Int,
    val rain48hIn: Double = 0.0
)

data class HourlyPoint(
    val isoTime: String,
    val hour: Int,
    val encinitas: SpotHourData,
    val laJolla: SpotHourData
)

data class DayForecast(
    val date: LocalDate,
    val dayIndex: Int,
    val dayOfWeek: DayOfWeek,
    val label: String,
    val shortDay: String,
    val shortDate: String,
    val hours: List<HourlyPoint>
) {
    val isWeekend: Boolean
        get() = dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY
}

data class TimeBlock(
    val name: String,
    val shortName: String,
    val startHour: Int,
    val endHour: Int
)

data class WetsuitTip(
    val warn: Boolean,
    val text: String
)

data class EvaluatedBlock(
    val day: DayForecast,
    val block: TimeBlock,
    val spotType: SpotType,
    val timeRange: String,
    val bestSubRange: String,
    val rating: Rating,
    val rankScore: Double,
    val planAhead: Boolean,
    val isPast: Boolean = false,
    val tideTrend: String,
    val primaryHeightFt: Double,
    val periodSec: Double,
    val windMph: Double,
    val rain48hIn: Double,
    val waterTempF: Double,
    val airTempF: Double,
    val skyLabel: String,
    val rainy: Boolean,
    val wetsuitTip: WetsuitTip?,
    val visibilityLabel: String?
)

data class DaySummary(
    val day: DayForecast,
    val surfBlocks: List<EvaluatedBlock>,
    val snorkelBlocks: List<EvaluatedBlock>
)

data class DashboardData(
    val topSurf: List<EvaluatedBlock>,
    val topSnorkel: List<EvaluatedBlock>,
    val days: List<DaySummary>
)
