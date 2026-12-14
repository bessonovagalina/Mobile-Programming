package com.example.astralite.data.repository

import android.content.Context
import com.example.astralite.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

interface ForecastApi {
    @POST
    suspend fun forecast(@Url url: String, @Header("Authorization") token: String, @Body body: RequestBody): ResponseBody
}

data class ForecastResult(val data: JSONObject, val cached: Boolean)

class ForecastRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("forecast_cache_v1", Context.MODE_PRIVATE)
    private val api = Retrofit.Builder().baseUrl("https://localhost/")
        .client(OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(150, TimeUnit.SECONDS).callTimeout(180, TimeUnit.SECONDS).build())
        .build().create(ForecastApi::class.java)
    private val endpoint = context.getString(com.example.astralite.R.string.forecast_proxy_url).trim().trimEnd('/')

    suspend fun load(profile: UserProfile, weekly: Boolean, date: LocalDate, refresh: Boolean): ForecastResult {
        val user = FirebaseAuth.getInstance().currentUser ?: error("Sign in first")
        require(user.uid == profile.uid) { "Account changed" }
        val birthDate = LocalDate.parse(profile.birthDate)
        val birthTime = if (profile.timeKnown) LocalTime.parse(profile.birthTime) else LocalTime.NOON
        val birth = JSONObject().put("year", birthDate.year).put("month", birthDate.monthValue)
            .put("day", birthDate.dayOfMonth).put("hour", birthTime.hour).put("minute", birthTime.minute)
            .put("city", profile.birthCity).put("lat", requireNotNull(profile.latitude))
            .put("lng", requireNotNull(profile.longitude)).put("tz_str", profile.timezone)
            .put("time_known", profile.timeKnown)
        val body = JSONObject().put("birth", birth).put(if (weekly) "week_start" else "date", date.toString())
            .put("include_interpretation_blocks", true)
        val key = MessageDigest.getInstance("SHA-256").digest((user.uid + weekly + body.toString()).toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val cached = withContext(Dispatchers.IO) { prefs.getString(key, null)?.let { runCatching { JSONObject(it) }.getOrNull() } }
        if (!refresh && cached != null) return ForecastResult(cached, true)
        try {
            require(endpoint.startsWith("https://") && endpoint != "https://localhost") {
                "Forecast server is not configured. See Endterm/server/README.md."
            }
            val token = user.getIdToken(false).await().token ?: error("Sign in again")
            val route = if (weekly) "weekly" else "daily"
            val response = api.forecast("$endpoint/forecast/$route", "Bearer $token", body.toString().toRequestBody("application/json".toMediaType()))
            val envelope = withContext(Dispatchers.IO) { response.use { JSONObject(it.string()) } }
            val data = envelope.optJSONObject("data") ?: envelope
            require(data.optJSONObject("content") != null) { "Unexpected forecast response" }
            check(FirebaseAuth.getInstance().currentUser?.uid == user.uid) { "Account changed" }
            withContext(Dispatchers.IO) {
                // Keep a bounded private cache, keyed by account, date, and exact birth input.
                val editor = prefs.edit()
                val keys = prefs.all.keys
                if (keys.size >= 60) keys.take(keys.size - 59).forEach { editor.remove(it) }
                editor.putString(key, data.toString()).apply()
            }
            return ForecastResult(data, false)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cached != null && FirebaseAuth.getInstance().currentUser?.uid == user.uid) return ForecastResult(cached, true)
            throw e
        }
    }
}
