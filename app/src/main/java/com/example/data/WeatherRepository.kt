package com.example.data

import com.example.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Real Live Weather via Open-Meteo (no API key required!).
 */
class WeatherRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchCurrentWeather(
        latitude: Double = 28.6139,
        longitude: Double = 77.2090,
        cityLabel: String = "New Delhi",
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Weather HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val current = json.getJSONObject("current")
                val code = current.optInt("weather_code", 0)
                WeatherSnapshot(
                    temperatureC = current.optDouble("temperature_2m", 0.0),
                    windKmh = current.optDouble("wind_speed_10m", 0.0),
                    humidityPercent = current.optInt("relative_humidity_2m", 0),
                    condition = weatherCodeLabel(code),
                    city = cityLabel,
                )
            }
        }
    }

    private fun weatherCodeLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mild"
    }
}
