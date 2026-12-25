/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Lightweight weather + astronomical solar repository for Nothing OS 5.0 Weather widgets.
 * Uses free no-key Open-Meteo API when online and offline solar calculations so Sunrise & Sunset
 * always displays accurate curves with zero Nothing cloud dependencies.
 */
object WeatherRepository {
    private const val PREFS = "nothing_weather_cache"
    private const val STALE_MS = 30 * 60 * 1000L
    private val executor = Executors.newSingleThreadExecutor()

    data class DayForecast(
        val label: String,
        val code: Int,
        val tempMax: Int,
        val tempMin: Int,
        val precipProb: Int,
    )

    data class WeatherSnapshot(
        val city: String,
        val tempC: Int,
        val highC: Int,
        val lowC: Int,
        val weatherCode: Int,
        val condition: String,
        val precipProb: Int,
        val humidity: Int,
        val windKmh: Int,
        val uvIndex: Int,
        val aqi: Int,
        val aqiLabel: String,
        val sunriseMinutes: Int,
        val sunsetMinutes: Int,
        val updatedAtMs: Long,
        val isLive: Boolean,
        val daily: List<DayForecast>,
    )

    fun load(context: Context): WeatherSnapshot {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("snapshot_json", null)
        if (raw != null) {
            runCatching { parseSnapshot(JSONObject(raw)) }.getOrNull()?.let { return it }
        }
        return offlineSolarSnapshot(context, getLastKnownLocation(context))
    }

    fun refreshAsync(context: Context, force: Boolean = false, onDone: (() -> Unit)? = null) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getLong("last_attempt_ms", 0L)
        if (!force && System.currentTimeMillis() - last < STALE_MS) {
            return
        }
        prefs.edit().putLong("last_attempt_ms", System.currentTimeMillis()).apply()
        val appCtx = context.applicationContext
        executor.execute {
            val snap = runCatching { fetchFromOpenMeteo(appCtx) }.getOrNull()
            if (snap != null) {
                prefs.edit().putString("snapshot_json", serialize(snap).toString()).apply()
            }
            onDone?.invoke()
        }
    }

    private fun getLastKnownLocation(context: Context): Location? {
        val hasFine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (hasFine) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) best = loc
        }
        return best
    }

    private fun fetchFromOpenMeteo(context: Context): WeatherSnapshot? {
        val loc = getLastKnownLocation(context)
        val lat = loc?.latitude ?: estimateLatFromTimezone()
        val lon = loc?.longitude ?: estimateLonFromTimezone()
        val city = resolveCityName(context, lat, lon)

        val weatherUrl = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,uv_index_max" +
            "&timezone=auto&forecast_days=5"
        val json = httpGetJson(weatherUrl) ?: return null
        val cur = json.getJSONObject("current")
        val dailyObj = json.getJSONObject("daily")
        val codes = dailyObj.getJSONArray("weather_code")
        val maxArr = dailyObj.getJSONArray("temperature_2m_max")
        val minArr = dailyObj.getJSONArray("temperature_2m_min")
        val popArr = dailyObj.optJSONArray("precipitation_probability_max")
        val uvArr = dailyObj.optJSONArray("uv_index_max")
        val sunriseArr = dailyObj.optJSONArray("sunrise")
        val sunsetArr = dailyObj.optJSONArray("sunset")
        val times = dailyObj.getJSONArray("time")

        val code = cur.optInt("weather_code", 0)
        val (defRise, defSet) = computeSolarMinutes(lat, lon)
        val sunriseMin = sunriseArr?.optString(0)?.let(::parseIsoMinutes) ?: defRise
        val sunsetMin = sunsetArr?.optString(0)?.let(::parseIsoMinutes) ?: defSet

        var aqi = 42
        runCatching {
            val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=$lat&longitude=$lon&current=us_aqi"
            httpGetJson(aqiUrl)?.optJSONObject("current")?.optInt("us_aqi", aqi)?.let {
                if (it > 0) aqi = it
            }
        }

        val daily = mutableListOf<DayForecast>()
        val cal = Calendar.getInstance()
        for (i in 0 until minOf(5, times.length())) {
            val dayLabel = if (i == 0) {
                "NOW"
            } else {
                cal.timeInMillis = System.currentTimeMillis() + i * 86_400_000L
                cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US)
                    ?.uppercase(Locale.US) ?: "D$i"
            }
            daily.add(
                DayForecast(
                    label = dayLabel,
                    code = codes.optInt(i, code),
                    tempMax = maxArr.optDouble(i, 24.0).roundToInt(),
                    tempMin = minArr.optDouble(i, 16.0).roundToInt(),
                    precipProb = popArr?.optInt(i, 0) ?: 0,
                )
            )
        }

        return WeatherSnapshot(
            city = city,
            tempC = cur.optDouble("temperature_2m", 24.0).roundToInt(),
            highC = maxArr.optDouble(0, 26.0).roundToInt(),
            lowC = minArr.optDouble(0, 17.0).roundToInt(),
            weatherCode = code,
            condition = conditionLabel(code),
            precipProb = popArr?.optInt(0, 0) ?: 0,
            humidity = cur.optInt("relative_humidity_2m", 55),
            windKmh = cur.optDouble("wind_speed_10m", 8.0).roundToInt(),
            uvIndex = uvArr?.optDouble(0, 3.0)?.roundToInt() ?: 3,
            aqi = aqi,
            aqiLabel = aqiLabel(aqi),
            sunriseMinutes = sunriseMin,
            sunsetMinutes = sunsetMin,
            updatedAtMs = System.currentTimeMillis(),
            isLive = true,
            daily = daily,
        )
    }

    private fun httpGetJson(urlStr: String): JSONObject? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            requestMethod = "GET"
        }
        return try {
            if (conn.responseCode == 200) {
                JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveCityName(context: Context, lat: Double, lon: Double): String {
        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val list = geocoder.getFromLocation(lat, lon, 1)
            val addr = list?.firstOrNull()
            val name = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
            if (!name.isNullOrBlank()) return name
        }
        return TimeZone.getDefault().id.substringAfterLast('/').replace('_', ' ')
    }

    private fun offlineSolarSnapshot(context: Context, loc: Location?): WeatherSnapshot {
        val lat = loc?.latitude ?: estimateLatFromTimezone()
        val lon = loc?.longitude ?: estimateLonFromTimezone()
        val (rise, set) = computeSolarMinutes(lat, lon)
        val city = resolveCityName(context, lat, lon)
        val cal = Calendar.getInstance()
        val daily = (0 until 5).map { i ->
            cal.timeInMillis = System.currentTimeMillis() + i * 86_400_000L
            val label = if (i == 0) "NOW" else {
                cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US)
                    ?.uppercase(Locale.US) ?: "D$i"
            }
            DayForecast(label, 0, 26, 17, 10)
        }
        return WeatherSnapshot(
            city = city,
            tempC = 24,
            highC = 26,
            lowC = 17,
            weatherCode = 0,
            condition = "Clear",
            precipProb = 10,
            humidity = 52,
            windKmh = 9,
            uvIndex = 4,
            aqi = 38,
            aqiLabel = "Good",
            sunriseMinutes = rise,
            sunsetMinutes = set,
            updatedAtMs = 0L,
            isLive = false,
            daily = daily,
        )
    }

    private fun estimateLatFromTimezone(): Double {
        val id = TimeZone.getDefault().id
        return when {
            id.contains("Kolkata") || id.contains("Calcutta") -> 13.08
            id.contains("London") -> 51.50
            id.contains("New_York") -> 40.71
            id.contains("Los_Angeles") -> 34.05
            id.contains("Tokyo") -> 35.68
            id.contains("Berlin") || id.contains("Paris") -> 48.85
            else -> 20.0
        }
    }

    private fun estimateLonFromTimezone(): Double {
        val offsetHours = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0
        return offsetHours * 15.0
    }

    /**
     * NOAA-style sunrise/sunset approximation in local minutes since midnight.
     */
    fun computeSolarMinutes(latDeg: Double, lonDeg: Double): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1)
        val eqTime = 229.18 * (
            0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma)
            )
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        val latRad = Math.toRadians(latDeg.coerceIn(-66.0, 66.0))
        val zenith = Math.toRadians(90.833)
        val cosH = (cos(zenith) / (cos(latRad) * cos(decl)) - tan(latRad) * tan(decl))
            .coerceIn(-1.0, 1.0)
        val haDeg = Math.toDegrees(acos(cosH))
        val tzOffsetMin = TimeZone.getDefault().getOffset(cal.timeInMillis) / 60_000.0
        val sunrise = (720.0 - 4.0 * (lonDeg + haDeg) - eqTime + tzOffsetMin).roundToInt()
            .coerceIn(0, 1439)
        val sunset = (720.0 - 4.0 * (lonDeg - haDeg) - eqTime + tzOffsetMin).roundToInt()
            .coerceIn(0, 1439)
        return sunrise to sunset
    }

    fun formatMinutes(totalMinutes: Int): String {
        val m = ((totalMinutes % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    fun currentMinutes(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    private fun parseIsoMinutes(iso: String): Int? {
        val t = iso.substringAfter('T', "")
        val parts = t.split(':')
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    fun conditionLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }

    fun aqiLabel(aqi: Int): String = when {
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Moderate"
        aqi <= 150 -> "Sensitive"
        aqi <= 200 -> "Unhealthy"
        else -> "Hazardous"
    }

    private fun serialize(s: WeatherSnapshot): JSONObject = JSONObject().apply {
        put("city", s.city)
        put("tempC", s.tempC)
        put("highC", s.highC)
        put("lowC", s.lowC)
        put("weatherCode", s.weatherCode)
        put("condition", s.condition)
        put("precipProb", s.precipProb)
        put("humidity", s.humidity)
        put("windKmh", s.windKmh)
        put("uvIndex", s.uvIndex)
        put("aqi", s.aqi)
        put("aqiLabel", s.aqiLabel)
        put("sunriseMinutes", s.sunriseMinutes)
        put("sunsetMinutes", s.sunsetMinutes)
        put("updatedAtMs", s.updatedAtMs)
        put("isLive", s.isLive)
        put("daily", org.json.JSONArray().apply {
            s.daily.forEach {
                put(JSONObject().apply {
                    put("label", it.label)
                    put("code", it.code)
                    put("tempMax", it.tempMax)
                    put("tempMin", it.tempMin)
                    put("precipProb", it.precipProb)
                })
            }
        })
    }

    private fun parseSnapshot(j: JSONObject): WeatherSnapshot {
        val arr = j.optJSONArray("daily")
        val daily = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        DayForecast(
                            label = o.optString("label", "D$i"),
                            code = o.optInt("code", 0),
                            tempMax = o.optInt("tempMax", 24),
                            tempMin = o.optInt("tempMin", 16),
                            precipProb = o.optInt("precipProb", 0),
                        )
                    )
                }
            }
        }
        return WeatherSnapshot(
            city = j.optString("city", "Local"),
            tempC = j.optInt("tempC", 24),
            highC = j.optInt("highC", 26),
            lowC = j.optInt("lowC", 17),
            weatherCode = j.optInt("weatherCode", 0),
            condition = j.optString("condition", "Clear"),
            precipProb = j.optInt("precipProb", 0),
            humidity = j.optInt("humidity", 50),
            windKmh = j.optInt("windKmh", 8),
            uvIndex = j.optInt("uvIndex", 3),
            aqi = j.optInt("aqi", 40),
            aqiLabel = j.optString("aqiLabel", "Good"),
            sunriseMinutes = j.optInt("sunriseMinutes", 360),
            sunsetMinutes = j.optInt("sunsetMinutes", 1080),
            updatedAtMs = j.optLong("updatedAtMs", 0L),
            isLive = j.optBoolean("isLive", false),
            daily = daily,
        )
    }
}
