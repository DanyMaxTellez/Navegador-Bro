package com.DanyMax.navegador.bro.data

import android.content.Context
import com.DanyMax.navegador.bro.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar

data class WeatherData(
    val tempC: Double,
    val code: Int,
    val isDay: Boolean,
    val city: String,
    val conditionEs: String,
) {
    val iconRes: Int
        get() = when {
            code == 0 -> if (isDay) R.drawable.weather_01 else R.drawable.weather_01n
            code <= 2 -> if (isDay) R.drawable.weather_02 else R.drawable.weather_02n
            code == 3 -> if (isDay) R.drawable.weather_04 else R.drawable.weather_04n
            code == 45 || code == 48 -> R.drawable.weather_50
            code in 51..57 || code in 80..82 -> R.drawable.weather_09
            code in 61..67 -> if (isDay) R.drawable.weather_10 else R.drawable.weather_10n
            code in 71..77 || code in 85..86 -> R.drawable.weather_13
            code >= 95 -> R.drawable.weather_11
            else -> if (isDay) R.drawable.weather_03 else R.drawable.weather_03n
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("t", tempC)
        put("c", code)
        put("d", isDay)
        put("city", city)
        put("cond", conditionEs)
    }

    companion object {
        fun fromJson(j: JSONObject): WeatherData = WeatherData(
            tempC = j.optDouble("t", 0.0),
            code = j.optInt("c", 0),
            isDay = j.optBoolean("d", true),
            city = j.optString("city"),
            conditionEs = j.optString("cond", "DESPEJADO"),
        )
    }
}

class WeatherService(context: Context) {
    private val cacheFile = File(context.filesDir, "bro_weather_cache.json")

    suspend fun loadCached(): WeatherData? = withContext(Dispatchers.IO) {
        try {
            if (!cacheFile.exists()) return@withContext null
            WeatherData.fromJson(JSONObject(cacheFile.readText()))
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetch(cityQuery: String? = null): WeatherData? = withContext(Dispatchers.IO) {
        val loc = if (!cityQuery.isNullOrBlank()) geocodeCity(cityQuery.trim()) else detectByIp()
        if (loc == null) return@withContext null
        val (lat, lon, city) = loc
        val data = fetchOpenMeteo(lat, lon, city) ?: fetchMetNorway(lat, lon, city)
        if (data != null) {
            try { cacheFile.writeText(data.toJson().toString()) } catch (_: Exception) {}
        }
        data
    }

    private fun geocodeCity(query: String): Triple<Double, Double, String>? {
        val enc = URLEncoder.encode(query, "UTF-8")
        val j = getJson("https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=1&language=es") ?: return null
        val arr = j.optJSONArray("results") ?: return null
        if (arr.length() == 0) return null
        val r = arr.getJSONObject(0)
        return Triple(r.getDouble("latitude"), r.getDouble("longitude"), r.optString("name", query))
    }

    private fun detectByIp(): Triple<Double, Double, String>? {
        val j = getJson("https://get.geojs.io/v1/ip/geo.json") ?: return null
        val lat = j.optString("latitude").toDoubleOrNull() ?: return null
        val lon = j.optString("longitude").toDoubleOrNull() ?: return null
        val city = j.optString("city").ifBlank { j.optString("region", "Mi ciudad") }
        return Triple(lat, lon, city)
    }

    private fun fetchOpenMeteo(lat: Double, lon: Double, city: String): WeatherData? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day"
        val cur = getJson(url)?.optJSONObject("current") ?: return null
        val code = cur.optInt("weather_code", 0)
        return WeatherData(
            tempC = cur.optDouble("temperature_2m", 0.0),
            code = code,
            isDay = cur.optInt("is_day", 1) != 0,
            city = city,
            conditionEs = conditionFromWmo(code),
        )
    }

    private fun fetchMetNorway(lat: Double, lon: Double, city: String): WeatherData? {
        val url = "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=%.4f&lon=%.4f".format(lat, lon)
        val ts = getJson(url)?.optJSONObject("properties")?.optJSONArray("timeseries") ?: return null
        if (ts.length() == 0) return null
        val details = ts.getJSONObject(0).optJSONObject("data")?.optJSONObject("instant")?.optJSONObject("details") ?: return null
        val temp = details.optDouble("air_temperature", Double.NaN)
        if (temp.isNaN()) return null
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return WeatherData(temp, 2, h in 6..19, city, conditionFromWmo(3))
    }

    private fun getJson(urlStr: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "NavegadorBro/2.0 (Android)")
            }
            if (conn.responseCode != 200) return null
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun conditionFromWmo(code: Int): String = when (code) {
        0 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("DESPEJADO", "CLEAR", "DÉGAGÉ")
        1, 2 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("PARCIALMENTE NUBLADO", "PARTLY CLOUDY", "PARTIELLEMENT NUAGEUX")
        3 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("NUBLADO", "CLOUDY", "NUAGEUX")
        45, 48 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("NIEBLA", "FOG", "BROUILLARD")
        in 51..57 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("LLOVIZNA", "DRIZZLE", "BRUINE")
        in 61..67, in 80..82 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("LLUVIA", "RAIN", "PLUIE")
        in 71..77, in 85..86 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("NIEVE", "SNOW", "NEIGE")
        in 95..99 -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("TORMENTA", "STORM", "ORAGE")
        else -> com.DanyMax.navegador.bro.i18n.BroI18n.tr("NUBLADO", "CLOUDY", "NUAGEUX")
    }
}
