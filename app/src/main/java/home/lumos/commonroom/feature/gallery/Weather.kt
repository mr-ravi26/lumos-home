package home.lumos.commonroom.feature.gallery

import home.lumos.commonroom.core.data.Place
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.roundToInt

data class Weather(val now: Int, val sky: String)

object OpenMeteo {
    fun weatherUrl(p: Place) = "https://api.open-meteo.com/v1/forecast?latitude=${p.latitude}&longitude=${p.longitude}" +
        "&current=temperature_2m,weather_code"

    fun searchUrl(name: String) = "https://geocoding-api.open-meteo.com/v1/search?count=6&name=${URLEncoder.encode(name, "UTF-8")}"

    fun parseWeather(json: String): Weather {
        val now = JSONObject(json).getJSONObject("current")
        return Weather(now.getDouble("temperature_2m").roundToInt(), sky(now.getInt("weather_code")))
    }

    fun parsePlaces(json: String): List<Place> {
        val found = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until found.length()).map { found.getJSONObject(it) }.map { p ->
            Place(listOf(p.getString("name"), p.optString("admin1"), p.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", "), p.getDouble("latitude"), p.getDouble("longitude"))
        }
    }

    /** WMO weather codes, in everyday words. */
    fun sky(code: Int) = when (code) {
        0 -> "Clear sky"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 66, 80 -> "Light rain"
        63, 81 -> "Rain"
        65, 67, 82 -> "Heavy rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> ""
    }
}
