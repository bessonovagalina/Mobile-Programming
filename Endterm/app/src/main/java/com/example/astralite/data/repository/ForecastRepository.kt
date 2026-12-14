package com.example.astralite.data.repository

import android.content.Context
import com.example.astralite.data.local.ForecastEntity
import com.example.astralite.data.local.JournalDatabase
import com.example.astralite.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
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

data class ForecastResult(val data: JSONObject, val cached: Boolean, val date: String, val warning: String? = null)

class ForecastRepository(context: Context) {
    private val dao = JournalDatabase.get(context).forecastDao()
    private val legacy = context.applicationContext.getSharedPreferences("forecast_cache_v1", Context.MODE_PRIVATE)
    private val api = Retrofit.Builder().baseUrl("https://localhost/")
        .client(OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(150, TimeUnit.SECONDS).callTimeout(180, TimeUnit.SECONDS).build())
        .build().create(ForecastApi::class.java)
    private val endpoint = context.getString(com.example.astralite.R.string.forecast_proxy_url).trim().trimEnd('/')

    private fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun birth(profile: UserProfile): JSONObject {
        val d = LocalDate.parse(profile.birthDate)
        val t = if (profile.timeKnown) LocalTime.parse(profile.birthTime) else LocalTime.NOON
        return JSONObject().put("year", d.year).put("month", d.monthValue)
            .put("day", d.dayOfMonth).put("hour", t.hour).put("minute", t.minute)
            .put("city", profile.birthCity).put("lat", requireNotNull(profile.latitude))
            .put("lng", requireNotNull(profile.longitude)).put("tz_str", profile.timezone)
            .put("time_known", profile.timeKnown)
    }

    private fun checkAccount(profile: UserProfile) {
        check(FirebaseAuth.getInstance().currentUser?.uid == profile.uid) { "Account changed" }
    }

    fun observeSavedDates(profile: UserProfile, weekly: Boolean) =
        dao.observe(profile.uid, if (weekly) "weekly" else "daily", digest(birth(profile).toString()))
            .map { rows -> if (FirebaseAuth.getInstance().currentUser?.uid == profile.uid) rows.map { it.forecastDate } else emptyList() }

    suspend fun load(profile: UserProfile, weekly: Boolean, date: LocalDate, refresh: Boolean): ForecastResult {
        checkAccount(profile)
        val user = FirebaseAuth.getInstance().currentUser ?: error("Sign in first")
        val birth = birth(profile)
        val period = if (weekly) "weekly" else "daily"
        val body = JSONObject().put("birth", birth).put(if (weekly) "week_start" else "date", date.toString())
            .put("include_interpretation_blocks", true)
        val key = digest(user.uid + weekly + body.toString())
        fun entity(payload: String) = ForecastEntity(key, user.uid, period, date.toString(), digest(birth.toString()), payload, System.currentTimeMillis())
        var cached = dao.get(user.uid, key)
        // Import the previous preference entry only when the exact account/date/profile key matches.
        if (cached == null) {
            val old = withContext(Dispatchers.IO) { legacy.getString(key, null) }
            if (old != null && runCatching { JSONObject(old).optJSONObject("content") != null }.getOrDefault(false)) {
                checkAccount(profile)
                dao.save(entity(old))
                cached = dao.get(user.uid, key)
                withContext(Dispatchers.IO) { legacy.edit().remove(key).apply() }
            }
        }
        checkAccount(profile)
        if (!refresh && cached != null) return ForecastResult(JSONObject(cached.payload), true, cached.forecastDate)
        try {
            require(endpoint.startsWith("https://") && endpoint != "https://localhost") { "Forecast server is not configured." }
            val token = user.getIdToken(false).await().token ?: error("Sign in again")
            val response = api.forecast("$endpoint/forecast/$period", "Bearer $token", body.toString().toRequestBody("application/json".toMediaType()))
            val envelope = withContext(Dispatchers.IO) { response.use { JSONObject(it.string()) } }
            val data = envelope.optJSONObject("data") ?: envelope
            require(data.optJSONObject("content") != null) { "Unexpected forecast response" }
            checkAccount(profile)
            dao.save(entity(data.toString()))
            checkAccount(profile)
            return ForecastResult(data, false, date.toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            checkAccount(profile)
            if (cached != null) return ForecastResult(JSONObject(cached.payload), true, cached.forecastDate, "Refresh failed. Showing the saved forecast.")
            throw e
        }
    }
}
