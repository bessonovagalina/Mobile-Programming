package com.example.astralite.data.remote

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import org.json.JSONObject

interface ForecastApi {
    @POST
    suspend fun forecast(@Url url: String, @Header("Authorization") token: String, @Body body: RequestBody): ResponseBody
}

/** The upstream response is an envelope containing flexible interpretation fields. */
data class ForecastResponseDto(val payload: JSONObject) {
    companion object {
        fun fromJson(envelope: JSONObject): ForecastResponseDto {
            val data = envelope.optJSONObject("data") ?: envelope
            require(data.optJSONObject("content") != null) { "Unexpected forecast response" }
            return ForecastResponseDto(data)
        }
    }
}
