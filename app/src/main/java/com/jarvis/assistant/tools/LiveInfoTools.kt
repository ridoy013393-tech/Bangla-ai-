package com.jarvis.assistant.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Free, key-less live internet tools: Open-Meteo weather, Aladhan prayer times,
 * and DuckDuckGo / Wikipedia instant search answers.
 */
class LiveInfoTools(context: Context) {
    private val appContext = context.applicationContext
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    fun getWeather(cityOverride: String?, defaultCity: String): JsonObject {
        return try {
            val coords = if (cityOverride.isNullOrBlank()) {
                lastKnownLocation() ?: geocodeCity(defaultCity.ifBlank { "Dhaka" })
            } else {
                geocodeCity(cityOverride.trim())
            }
            val label = coords?.third ?: (cityOverride?.ifBlank { defaultCity } ?: "Dhaka")
            val lat = coords?.first ?: 23.8103
            val lon = coords?.second ?: 90.4125

            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1"
            val body = getString(url) ?: return DirectTools.err("network_error", "Could not reach weather service.")
            val root = JsonParser.parseString(body).asJsonObject
            val cur = root.getAsJsonObject("current")
            val daily = root.getAsJsonObject("daily")
            val temp = cur?.get("temperature_2m")?.asDouble ?: 0.0
            val feels = cur?.get("apparent_temperature")?.asDouble ?: temp
            val humidity = cur?.get("relative_humidity_2m")?.asInt ?: 0
            val wind = cur?.get("wind_speed_10m")?.asDouble ?: 0.0
            val code = cur?.get("weather_code")?.asInt ?: 0
            val maxT = daily?.getAsJsonArray("temperature_2m_max")?.get(0)?.asDouble
            val minT = daily?.getAsJsonArray("temperature_2m_min")?.get(0)?.asDouble
            val rainProb = daily?.getAsJsonArray("precipitation_probability_max")?.get(0)?.asInt

            JsonObject().apply {
                addProperty("ok", true)
                addProperty("location", label)
                addProperty("temperature_c", temp)
                addProperty("feels_like_c", feels)
                addProperty("condition", weatherCodeText(code))
                addProperty("humidity_percent", humidity)
                addProperty("wind_kmh", wind)
                if (maxT != null) addProperty("today_high_c", maxT)
                if (minT != null) addProperty("today_low_c", minT)
                if (rainProb != null) addProperty("rain_chance_percent", rainProb)
            }
        } catch (_: Exception) {
            DirectTools.err("weather_failed", "Could not fetch weather right now.")
        }
    }

    fun getPrayerTimes(cityOverride: String?, defaultCity: String): JsonObject {
        return try {
            val city = cityOverride?.trim()?.ifEmpty { null }
            val url = if (city == null) {
                val loc = lastKnownLocation()
                if (loc != null) {
                    "https://api.aladhan.com/v1/timings?latitude=${loc.first}&longitude=${loc.second}&method=1"
                } else {
                    val enc = URLEncoder.encode(defaultCity.ifBlank { "Dhaka" }, "UTF-8")
                    "https://api.aladhan.com/v1/timingsByCity?city=$enc&country=Bangladesh&method=1"
                }
            } else {
                val enc = URLEncoder.encode(city, "UTF-8")
                "https://api.aladhan.com/v1/timingsByCity?city=$enc&country=&method=1"
            }

            val body = getString(url) ?: return DirectTools.err("network_error", "Could not reach prayer time service.")
            val root = JsonParser.parseString(body).asJsonObject
            val data = root.getAsJsonObject("data")
            val timings = data?.getAsJsonObject("timings")
                ?: return DirectTools.err("parse_failed", "Prayer times unavailable.")
            val dateReadable = data.getAsJsonObject("date")?.get("readable")?.asString.orEmpty()

            JsonObject().apply {
                addProperty("ok", true)
                addProperty("location", city ?: defaultCity.ifBlank { "Local" })
                addProperty("date", dateReadable)
                addProperty("fajr", timings.get("Fajr")?.asString.orEmpty())
                addProperty("sunrise", timings.get("Sunrise")?.asString.orEmpty())
                addProperty("dhuhr", timings.get("Dhuhr")?.asString.orEmpty())
                addProperty("asr", timings.get("Asr")?.asString.orEmpty())
                addProperty("maghrib", timings.get("Maghrib")?.asString.orEmpty())
                addProperty("isha", timings.get("Isha")?.asString.orEmpty())
            }
        } catch (_: Exception) {
            DirectTools.err("prayer_failed", "Could not fetch prayer times.")
        }
    }

    fun webSearch(query: String, preferBengali: Boolean): JsonObject {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return DirectTools.err("empty_query", "Search query is empty.")
        return try {
            val enc = URLEncoder.encode(cleaned, "UTF-8")
            // Try DuckDuckGo Instant Answer first
            val ddgUrl = "https://api.duckduckgo.com/?q=$enc&format=json&no_html=1&skip_disambig=1"
            val ddgBody = getString(ddgUrl)
            var answer = ""
            var source = ""
            if (!ddgBody.isNullOrBlank()) {
                val obj = JsonParser.parseString(ddgBody).asJsonObject
                val abs = obj.get("AbstractText")?.asString.orEmpty().trim()
                val ans = obj.get("Answer")?.asString.orEmpty().trim()
                if (abs.isNotEmpty()) {
                    answer = abs.take(500)
                    source = obj.get("AbstractURL")?.asString.orEmpty()
                } else if (ans.isNotEmpty()) {
                    answer = ans.take(400)
                    source = "DuckDuckGo"
                } else {
                    val topics = obj.getAsJsonArray("RelatedTopics")
                    val first = topics?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                    val text = first?.get("Text")?.asString.orEmpty().trim()
                    if (text.isNotEmpty()) {
                        answer = text.take(450)
                        source = first?.get("FirstURL")?.asString.orEmpty()
                    }
                }
            }

            // Fallback to Wikipedia summary (Bengali first if requested, then English)
            if (answer.isEmpty()) {
                val langs = if (preferBengali) listOf("bn", "en") else listOf("en", "bn")
                for (lang in langs) {
                    val wikiUrl = "https://$lang.wikipedia.org/api/rest_v1/page/summary/${enc.replace("+", "%20")}"
                    val wikiBody = getString(wikiUrl) ?: continue
                    val wObj = try { JsonParser.parseString(wikiBody).asJsonObject } catch (_: Exception) { continue }
                    val extract = wObj.get("extract")?.asString.orEmpty().trim()
                    if (extract.isNotEmpty()) {
                        answer = extract.take(500)
                        source = wObj.getAsJsonObject("content_urls")
                            ?.getAsJsonObject("desktop")?.get("page")?.asString.orEmpty()
                        break
                    }
                }
            }

            if (answer.isEmpty()) {
                return JsonObject().apply {
                    addProperty("ok", true)
                    addProperty("answer", "No short instant answer found. You can open a web search URL if needed.")
                    addProperty("search_url", "https://www.google.com/search?q=$enc")
                }
            }
            JsonObject().apply {
                addProperty("ok", true)
                addProperty("query", cleaned)
                addProperty("answer", answer)
                if (source.isNotEmpty()) addProperty("source", source)
            }
        } catch (_: Exception) {
            DirectTools.err("search_failed", "Could not run live search right now.")
        }
    }

    private fun geocodeCity(city: String): Triple<Double, Double, String>? {
        val enc = URLEncoder.encode(city, "UTF-8")
        val body = getString("https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=1&format=json")
            ?: return null
        val root = JsonParser.parseString(body).asJsonObject
        val first = root.getAsJsonArray("results")?.firstOrNull()?.asJsonObject ?: return null
        val lat = first.get("latitude")?.asDouble ?: return null
        val lon = first.get("longitude")?.asDouble ?: return null
        val name = first.get("name")?.asString ?: city
        return Triple(lat, lon, name)
    }

    @SuppressLint("MissingPermission")
    private fun lastKnownLocation(): Triple<Double, Double, String>? {
        val granted = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return try {
            val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                ?: return null
            Triple(loc.latitude, loc.longitude, "Current Location")
        } catch (_: Exception) {
            null
        }
    }

    private fun getString(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisAndroidAssistant/1.0")
            .build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    private fun weatherCodeText(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light drizzle"
        61, 63, 65 -> "Rain"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable weather"
    }
}
