package com.graphium.clock.data.model

data class WorldClockModel(
    val city: String,
    val timeZoneId: String,
    val country: String? = null
)
