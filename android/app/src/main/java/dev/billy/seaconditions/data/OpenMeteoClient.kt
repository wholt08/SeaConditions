package dev.billy.seaconditions.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class OpenMeteoClient {

    suspend fun fetchSevenDayForecast(): List<DayForecast> = coroutineScope {
        val encMarineUrl = "https://marine-api.open-meteo.com/v1/marine?latitude=33.0462&longitude=-117.2922&hourly=swell_wave_height,swell_wave_period,wave_height,sea_level_height_msl,sea_surface_temperature&length_unit=imperial&temperature_unit=fahrenheit&timezone=America/Los_Angeles&forecast_days=7"
        val ljMarineUrl = "https://marine-api.open-meteo.com/v1/marine?latitude=32.8505&longitude=-117.2727&hourly=swell_wave_height,swell_wave_period,wave_height,sea_level_height_msl,sea_surface_temperature&length_unit=imperial&temperature_unit=fahrenheit&timezone=America/Los_Angeles&forecast_days=7"
        val encWeatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=33.0462&longitude=-117.2922&hourly=wind_speed_10m,precipitation,temperature_2m,weather_code&wind_speed_unit=mph&precipitation_unit=inch&temperature_unit=fahrenheit&timezone=America/Los_Angeles&past_days=2&forecast_days=7"
        val ljWeatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=32.8505&longitude=-117.2727&hourly=wind_speed_10m,precipitation,temperature_2m,weather_code&wind_speed_unit=mph&precipitation_unit=inch&temperature_unit=fahrenheit&timezone=America/Los_Angeles&past_days=2&forecast_days=7"

        val encMarineDef = async { getJson(encMarineUrl) }
        val ljMarineDef = async { getJson(ljMarineUrl) }
        val encWeatherDef = async { getJson(encWeatherUrl) }
        val ljWeatherDef = async { getJson(ljWeatherUrl) }

        buildDataset(
            encMarineDef.await(),
            ljMarineDef.await(),
            encWeatherDef.await(),
            ljWeatherDef.await()
        )
    }

    private suspend fun getJson(urlString: String): JSONObject = withContext(Dispatchers.IO) {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Open-Meteo returned HTTP $code")
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun buildDataset(
        encM: JSONObject,
        ljM: JSONObject,
        encW: JSONObject,
        ljW: JSONObject
    ): List<DayForecast> {
        val encHourlyW = encW.getJSONObject("hourly")
        val encWTimes = encHourlyW.getJSONArray("time")
        val encWMap = HashMap<String, WeatherSample>(encWTimes.length())
        for (i in 0 until encWTimes.length()) {
            encWMap[encWTimes.getString(i)] = WeatherSample(
                windMph = encHourlyW.getJSONArray("wind_speed_10m").optDouble(i, 0.0),
                precipIn = encHourlyW.getJSONArray("precipitation").optDouble(i, 0.0),
                airTempF = encHourlyW.getJSONArray("temperature_2m").optDouble(i, 65.0),
                weatherCode = encHourlyW.getJSONArray("weather_code").optInt(i, 0),
                rain48hIn = 0.0
            )
        }

        val ljHourlyW = ljW.getJSONObject("hourly")
        val ljWTimes = ljHourlyW.getJSONArray("time")
        val ljPrecips = ljHourlyW.getJSONArray("precipitation")
        val ljWMap = HashMap<String, WeatherSample>(ljWTimes.length())
        for (i in 0 until ljWTimes.length()) {
            var rain48h = 0.0
            val start = maxOf(0, i - 47)
            for (j in start..i) {
                rain48h += ljPrecips.optDouble(j, 0.0)
            }
            ljWMap[ljWTimes.getString(i)] = WeatherSample(
                windMph = ljHourlyW.getJSONArray("wind_speed_10m").optDouble(i, 0.0),
                precipIn = ljPrecips.optDouble(i, 0.0),
                airTempF = ljHourlyW.getJSONArray("temperature_2m").optDouble(i, 65.0),
                weatherCode = ljHourlyW.getJSONArray("weather_code").optInt(i, 0),
                rain48hIn = rain48h
            )
        }

        val encHM = encM.getJSONObject("hourly")
        val ljHM = ljM.getJSONObject("hourly")
        val mTimes = encHM.getJSONArray("time")

        val daysMap = LinkedHashMap<LocalDate, MutableList<HourlyPoint>>()
        for (i in 0 until mTimes.length()) {
            val iso = mTimes.getString(i)
            val date = LocalDate.parse(iso.substring(0, 10))
            val hour = iso.substring(11, 13).toInt()
            val ew = encWMap[iso] ?: WeatherSample()
            val lw = ljWMap[iso] ?: WeatherSample()

            val point = HourlyPoint(
                isoTime = iso,
                hour = hour,
                encinitas = SpotHourData(
                    waveFt = encHM.getJSONArray("wave_height").optDouble(i, 0.0),
                    swellFt = encHM.getJSONArray("swell_wave_height").optDouble(i, 0.0),
                    periodSec = encHM.getJSONArray("swell_wave_period").optDouble(i, 0.0),
                    tideFt = encHM.getJSONArray("sea_level_height_msl").optDouble(i, 0.0),
                    waterTempF = encHM.getJSONArray("sea_surface_temperature").optDouble(i, 62.0),
                    windMph = ew.windMph,
                    precipIn = ew.precipIn,
                    airTempF = ew.airTempF,
                    weatherCode = ew.weatherCode
                ),
                laJolla = SpotHourData(
                    waveFt = ljHM.getJSONArray("wave_height").optDouble(i, 0.0),
                    swellFt = ljHM.getJSONArray("swell_wave_height").optDouble(i, 0.0),
                    periodSec = ljHM.getJSONArray("swell_wave_period").optDouble(i, 10.0),
                    tideFt = ljHM.getJSONArray("sea_level_height_msl").optDouble(i, 0.0),
                    waterTempF = ljHM.getJSONArray("sea_surface_temperature").optDouble(i, 62.0),
                    windMph = lw.windMph,
                    precipIn = lw.precipIn,
                    airTempF = lw.airTempF,
                    weatherCode = lw.weatherCode,
                    rain48hIn = lw.rain48hIn
                )
            )
            daysMap.getOrPut(date) { mutableListOf() }.add(point)
        }

        val labelFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
        val shortDayFmt = DateTimeFormatter.ofPattern("EEE", Locale.US)
        val shortDateFmt = DateTimeFormatter.ofPattern("M/d", Locale.US)

        return daysMap.entries.mapIndexed { idx, (date, hours) ->
            DayForecast(
                date = date,
                dayIndex = idx,
                dayOfWeek = date.dayOfWeek,
                label = date.format(labelFmt),
                shortDay = date.format(shortDayFmt),
                shortDate = date.format(shortDateFmt),
                hours = hours
            )
        }
    }

    private data class WeatherSample(
        val windMph: Double = 0.0,
        val precipIn: Double = 0.0,
        val airTempF: Double = 65.0,
        val weatherCode: Int = 0,
        val rain48hIn: Double = 0.0
    )
}
