package com.krishna.zevu.integrations

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.krishna.zevu.ZevuApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class WeatherSnapshot(
    val available: Boolean = false,
    val temperatureC: Double? = null,
    val feelsLikeC: Double? = null,
    val humidityPercent: Int? = null,
    val condition: String = "Unavailable",
    val iconSymbol: String = "—",
    val cityName: String = "",
    val updatedAtMs: Long = 0L,
    val statusMessage: String = "Weather disabled"
)

/**
 * Privacy-respecting, opt-in Weather provider powered by Open-Meteo (zero API key, zero tracking).
 * - Never invents temperatures.
 * - Never polls continuously; refreshes manually or when cache is older than 45 minutes.
 * - Works with manual city selection OR optional coarse location permission.
 */
object WeatherManager {

    private const val PREF_NAME = "zevu_weather_cache"
    private const val CACHE_TTL_MS = 45 * 60 * 1000L

    private val _weather = MutableStateFlow(WeatherSnapshot())
    val weather: StateFlow<WeatherSnapshot> = _weather.asStateFlow()

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString("json", null) ?: return
        runCatching {
            val o = JSONObject(raw)
            _weather.value = WeatherSnapshot(
                available = true,
                temperatureC = o.getDouble("temp"),
                feelsLikeC = o.optDouble("feels").takeIf { !it.isNaN() },
                humidityPercent = o.optInt("hum", -1).takeIf { it >= 0 },
                condition = o.optString("cond", "Clear"),
                iconSymbol = o.optString("icon", "☀"),
                cityName = o.optString("city", ""),
                updatedAtMs = o.optLong("ts", 0L),
                statusMessage = "Cached"
            )
        }
    }

    suspend fun refreshIfNeeded(context: Context, force: Boolean = false): WeatherSnapshot {
        val cfg = ZevuApp.instance.preferences.current()
        if (!cfg.weatherEnabled) {
            return _weather.value.copy(statusMessage = "Weather disabled in Studio").also {
                if (!_weather.value.available) _weather.value = it
            }
        }
        val age = System.currentTimeMillis() - _weather.value.updatedAtMs
        if (!force && _weather.value.available && age in 0..CACHE_TTL_MS &&
            _weather.value.cityName.equals(cfg.weatherCity, ignoreCase = true)
        ) {
            return _weather.value
        }

        return withContext(Dispatchers.IO) {
            try {
                val coords = if (cfg.weatherUseLocation) {
                    getCoarseLocation(context)
                } else null

                val (lat, lon, resolvedCity) = if (coords != null) {
                    Triple(coords.first, coords.second, cfg.weatherCity.ifBlank { "Current Location" })
                } else {
                    geocodeCity(cfg.weatherCity.ifBlank { "New Delhi" })
                        ?: return@withContext markUnavailable("City not found")
                }

                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code" +
                    "&timezone=auto"
                val body = httpGet(url) ?: return@withContext markUnavailable("Offline or unreachable")
                val cur = JSONObject(body).getJSONObject("current")
                val temp = cur.getDouble("temperature_2m")
                val feels = cur.optDouble("apparent_temperature", Double.NaN)
                val hum = cur.optInt("relative_humidity_2m", -1)
                val code = cur.optInt("weather_code", 0)
                val (cond, sym) = mapWmoCode(code)

                val snap = WeatherSnapshot(
                    available = true,
                    temperatureC = temp,
                    feelsLikeC = feels.takeIf { !it.isNaN() },
                    humidityPercent = hum.takeIf { it >= 0 },
                    condition = cond,
                    iconSymbol = sym,
                    cityName = resolvedCity,
                    updatedAtMs = System.currentTimeMillis(),
                    statusMessage = "Updated"
                )
                saveCache(context, snap)
                _weather.value = snap
                snap
            } catch (_: Throwable) {
                markUnavailable("Weather unavailable")
            }
        }
    }

    private fun markUnavailable(msg: String): WeatherSnapshot {
        val current = _weather.value
        val next = current.copy(statusMessage = msg)
        _weather.value = next
        return next
    }

    private fun geocodeCity(city: String): Triple<Double, Double, String>? {
        val encoded = URLEncoder.encode(city.trim(), "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
        val body = httpGet(url) ?: return null
        val results = JSONObject(body).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        return Triple(first.getDouble("latitude"), first.getDouble("longitude"), first.optString("name", city))
    }

    private fun getCoarseLocation(context: Context): Pair<Double, Double>? {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        return runCatching {
            val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            loc?.let { it.latitude to it.longitude }
        }.getOrNull()
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun saveCache(context: Context, snap: WeatherSnapshot) {
        val o = JSONObject().apply {
            put("temp", snap.temperatureC ?: 0.0)
            put("feels", snap.feelsLikeC ?: Double.NaN)
            put("hum", snap.humidityPercent ?: -1)
            put("cond", snap.condition)
            put("icon", snap.iconSymbol)
            put("city", snap.cityName)
            put("ts", snap.updatedAtMs)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString("json", o.toString()).apply()
    }

    private fun mapWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "Clear" to "☀"
        1, 2 -> "Partly Cloudy" to "⛅"
        3 -> "Cloudy" to "☁"
        45, 48 -> "Foggy" to "🌫"
        51, 53, 55 -> "Drizzle" to "🌦"
        61, 63, 65, 80, 81, 82 -> "Rain" to "🌧"
        71, 73, 75 -> "Snow" to "❄"
        95, 96, 99 -> "Thunderstorm" to "⛈"
        else -> "Clear" to "☀"
    }
}
