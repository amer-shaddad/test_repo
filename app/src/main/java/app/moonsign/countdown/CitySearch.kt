package app.moonsign.countdown

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class City(
    val name: String,
    val region: String,
    val country: String,
    val timezone: String,
) {
    val label: String
        get() = listOf(name, region, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
}

/**
 * Looks up a birth city with the free Open-Meteo geocoding service.
 * It returns the city's time zone, which is what turns a local birth
 * time into an exact moment (including historical daylight saving).
 */
object CitySearch {
    suspend fun search(query: String): List<City> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val url = URL("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=10&language=en&format=json")
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        try {
            if (conn.responseCode != 200) error("Search failed (${conn.responseCode})")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            (0 until results.length()).mapNotNull { i ->
                val o = results.getJSONObject(i)
                val tz = o.optString("timezone")
                if (tz.isBlank()) null else City(
                    name = o.optString("name"),
                    region = o.optString("admin1"),
                    country = o.optString("country"),
                    timezone = tz,
                )
            }
        } finally {
            conn.disconnect()
        }
    }
}
