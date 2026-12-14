package com.example.astralite.domain.model

import org.json.JSONObject

/** A forecast for the requested period, independent of its network or Room origin. */
data class ForecastResult(val data: JSONObject, val cached: Boolean, val date: String, val warning: String? = null)
