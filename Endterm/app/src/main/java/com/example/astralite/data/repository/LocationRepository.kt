package com.example.astralite.data.repository

import com.example.astralite.domain.model.BirthLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class LocationRepository {
    suspend fun search(query: String): List<BirthLocation> = withContext(Dispatchers.IO) {
        val name = URLEncoder.encode(query.trim(), "UTF-8")
        val connection = URL("https://geocoding-api.open-meteo.com/v1/search?name=$name&count=8&language=en&format=json").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            if (connection.responseCode != 200) error("City search unavailable. Try again.")
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val results = json.optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val item = results.getJSONObject(i)
                    val zone = item.optString("timezone")
                    val lat = item.optDouble("latitude")
                    val lng = item.optDouble("longitude")
                    if (zone.isBlank() || !lat.isFinite() || !lng.isFinite()) continue
                    val label = listOf(item.optString("name"), item.optString("admin1"), item.optString("country"))
                        .filter { it.isNotBlank() }.distinct().joinToString(", ")
                    add(BirthLocation(label, lat, lng, zone))
                }
            }
        } finally { connection.disconnect() }
    }
}
