package dev.billy.seaconditions.domain

import dev.billy.seaconditions.data.*
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

object ConditionsEngine {

    fun evaluate(days: List<DayForecast>, prefs: UserPrefs): DashboardData {
        val nowPt = ZonedDateTime.now(ZoneId.of("America/Los_Angeles"))
        val today = nowPt.toLocalDate()
        val currentHour = nowPt.hour

        val allSurf = mutableListOf<EvaluatedBlock>()
        val allSnorkel = mutableListOf<EvaluatedBlock>()

        val summaries = days.map { day ->
            val blocks = getDayBlocks(day, prefs)
            val surfBlocks = blocks.mapNotNull { evaluateBlock(day, it, SpotType.SURF, prefs, today, currentHour) }
            val snorkelBlocks = blocks.mapNotNull { evaluateBlock(day, it, SpotType.SNORKEL, prefs, today, currentHour) }
            allSurf += surfBlocks.filterNot { it.isPast }
            allSnorkel += snorkelBlocks.filterNot { it.isPast }
            DaySummary(day, surfBlocks, snorkelBlocks)
        }

        val comparator = compareByDescending<EvaluatedBlock> { it.rating.weight }
            .thenByDescending { it.rankScore }

        return DashboardData(
            topSurf = allSurf.sortedWith(comparator).take(3),
            topSnorkel = allSnorkel.sortedWith(comparator).take(3),
            days = summaries
        )
    }

    fun getDayBlocks(day: DayForecast, prefs: UserPrefs): List<TimeBlock> {
        if (day.isWeekend) {
            return listOf(TimeBlock("All Day", "All Day", 6, 18))
        }
        val blocks = mutableListOf<TimeBlock>()
        if (prefs.workStartHour > 6) {
            blocks += TimeBlock("Dawn Patrol", "Dawn", 6, prefs.workStartHour - 1)
        }
        if (prefs.workEndHour < 19) {
            blocks += TimeBlock("Afternoon", "PM", prefs.workEndHour, 18)
        }
        return blocks
    }

    fun scoreSurfHour(h: SpotHourData, prefs: UserPrefs): Pair<Rating, Double> {
        val rainy = isRainy(h.weatherCode, h.precipIn)
        val baseGo = h.waveFt in 1.0..prefs.surfMaxWaveFt &&
            h.periodSec in 8.0..13.0 &&
            h.windMph < prefs.surfMaxWindMph
        val isGo = baseGo && !rainy
        val isFair = !isGo &&
            h.waveFt in 1.0..(prefs.surfMaxWaveFt + 0.5) &&
            h.windMph < (prefs.surfMaxWindMph + 4)

        val rating = when {
            isGo -> Rating.GO
            isFair -> Rating.FAIR
            else -> Rating.SKIP
        }
        val score = when (rating) {
            Rating.GO -> 80.0 + max(0.0, 10.0 - abs(h.waveFt - 2.2) * 5.0) + max(0.0, 10.0 - h.windMph)
            Rating.FAIR -> 45.0 + max(0.0, 10.0 - h.windMph * 0.6) - if (rainy) 8.0 else 0.0
            Rating.SKIP -> max(0.0, 20.0 - h.windMph)
        }
        return rating to score
    }

    fun scoreSnorkelHour(h: SpotHourData, prefs: UserPrefs): Pair<Rating, Double> {
        val isGo = h.swellFt < prefs.snorkelMaxSwellFt &&
            h.windMph < prefs.snorkelMaxWindMph &&
            h.rain48hIn <= 0.001
        val isFair = !isGo &&
            h.swellFt < (prefs.snorkelMaxSwellFt + 0.5) &&
            h.windMph < (prefs.snorkelMaxWindMph + 2) &&
            h.rain48hIn < 0.05

        val rating = when {
            isGo -> Rating.GO
            isFair -> Rating.FAIR
            else -> Rating.SKIP
        }
        val score = when (rating) {
            Rating.GO -> 82.0 + max(0.0, (prefs.snorkelMaxSwellFt - h.swellFt) * 6.0) +
                max(0.0, (prefs.snorkelMaxWindMph - h.windMph) * 1.2)
            Rating.FAIR -> 45.0 + max(0.0, (prefs.snorkelMaxSwellFt + 0.5 - h.swellFt) * 5.0)
            Rating.SKIP -> max(0.0, 20.0 - h.swellFt * 4.0)
        }
        return rating to score
    }

    private fun evaluateBlock(
        day: DayForecast,
        block: TimeBlock,
        spotType: SpotType,
        prefs: UserPrefs,
        today: java.time.LocalDate,
        currentHour: Int
    ): EvaluatedBlock? {
        val isToday = day.date == today
        val isPast = isToday && currentHour > block.endHour
        val effectiveStart = if (isToday && !isPast && currentHour > block.startHour) currentHour else block.startHour
        val hours = day.hours.filter { it.hour in effectiveStart..block.endHour }
        if (hours.isEmpty()) return null

        val scored = hours.map { pt ->
            val data = if (spotType == SpotType.SURF) pt.encinitas else pt.laJolla
            val (rating, score) = if (spotType == SpotType.SURF) {
                scoreSurfHour(data, prefs)
            } else {
                scoreSnorkelHour(data, prefs)
            }
            Triple(pt, data, rating to score)
        }

        val goList = scored.filter { it.third.first == Rating.GO }
        val fairList = scored.filter { it.third.first == Rating.FAIR }
        val minNeeded = if (hours.size <= 2) 1 else 2

        val rating = when {
            goList.size >= minNeeded -> Rating.GO
            goList.size + fairList.size >= minNeeded -> Rating.FAIR
            else -> Rating.SKIP
        }

        val rep = goList.ifEmpty { fairList.ifEmpty { scored } }
        val firstTide = rep.first().second.tideFt
        val lastTide = rep.last().second.tideFt
        val tideDelta = lastTide - firstTide
        val tideTrend = when {
            tideDelta > 0.25 -> "Rising ↑"
            tideDelta < -0.25 -> "Falling ↓"
            else -> "Slack →"
        }

        val planAhead = day.dayIndex >= 2
        val avgScore = rep.map { it.third.second }.average()
        val rankScore = avgScore + if (planAhead) 4.0 else 0.0
        val timeRange = "${formatHour(effectiveStart)}–${formatHour(block.endHour + 1)}"
        val bestSub = if (hours.size > 4 && goList.isNotEmpty() && goList.size < hours.size) {
            "Peak ${formatHour(goList.first().first.hour)}–${formatHour(goList.last().first.hour + 1)}"
        } else {
            ""
        }

        val waterTemp = rep.map { it.second.waterTempF }.average()
        val airTemp = rep.map { it.second.airTempF }.average()
        val wind = rep.map { it.second.windMph }.average()
        val period = rep.map { it.second.periodSec }.average()
        val rainy = rep.any { isRainy(it.second.weatherCode, it.second.precipIn) }
        val sky = if (rainy) "🌧️ Rain" else describeWeather(rep.first().second.weatherCode, 0.0)

        return if (spotType == SpotType.SURF) {
            EvaluatedBlock(
                day = day,
                block = block,
                spotType = spotType,
                timeRange = timeRange,
                bestSubRange = bestSub,
                rating = rating,
                rankScore = rankScore,
                planAhead = planAhead,
                isPast = isPast,
                tideTrend = tideTrend,
                primaryHeightFt = rep.map { it.second.waveFt }.average(),
                periodSec = period,
                windMph = wind,
                rain48hIn = 0.0,
                waterTempF = waterTemp,
                airTempF = airTemp,
                skyLabel = sky,
                rainy = rainy,
                wetsuitTip = getWetsuitTip(waterTemp, prefs.wetsuit),
                visibilityLabel = null
            )
        } else {
            val swell = rep.map { it.second.swellFt }.average()
            val rain48h = rep.maxOf { it.second.rain48hIn }
            EvaluatedBlock(
                day = day,
                block = block,
                spotType = spotType,
                timeRange = timeRange,
                bestSubRange = bestSub,
                rating = rating,
                rankScore = rankScore,
                planAhead = planAhead,
                isPast = isPast,
                tideTrend = tideTrend,
                primaryHeightFt = swell,
                periodSec = period,
                windMph = wind,
                rain48hIn = rain48h,
                waterTempF = waterTemp,
                airTempF = airTemp,
                skyLabel = sky,
                rainy = rainy,
                wetsuitTip = null,
                visibilityLabel = estimateVisibility(swell, period, wind, rain48h, tideTrend)
            )
        }
    }

    fun getWetsuitTip(waterTempF: Double, suit: WetsuitType): WetsuitTip {
        val t = waterTempF.roundToInt()
        return when {
            waterTempF < suit.minBarelyF -> WetsuitTip(
                warn = true,
                text = "Water is ${t}°F — cold for your ${suit.label}; you may want a hood, booties, or thicker suit today."
            )
            waterTempF < suit.minComfyF -> WetsuitTip(
                warn = true,
                text = "Water is ${t}°F — slightly chilly for a ${suit.label}; consider a hood or booties if you go out."
            )
            else -> WetsuitTip(
                warn = false,
                text = "Water ${t}°F — comfortable for your ${suit.label}."
            )
        }
    }

    private fun estimateVisibility(
        swell: Double,
        period: Double,
        wind: Double,
        rain48h: Double,
        tideTrend: String
    ): String {
        if (rain48h >= 0.05 || swell >= 2.5 || wind >= 10) return "Murky"
        if (swell < 2.0 && wind < 8 && rain48h <= 0.001 && period < 13) {
            return if (tideTrend.startsWith("Rising")) "Clear (Incoming Tide)" else "Clear"
        }
        return "Moderate"
    }

    fun isRainy(code: Int, precip: Double): Boolean =
        precip > 0.005 || code in 51..67 || code in 80..99

    fun describeWeather(code: Int, precip: Double): String = when {
        isRainy(code, precip) -> "🌧️ Rain"
        code == 45 || code == 48 -> "🌫️ Fog"
        code == 3 -> "☁️ Overcast"
        code == 1 || code == 2 -> "⛅ Partly Cloudy"
        else -> "☀️ Clear"
    }

    fun formatHour(h: Int): String = when {
        h == 0 -> "12a"
        h < 12 -> "${h}a"
        h == 12 -> "12p"
        else -> "${h - 12}p"
    }
}
