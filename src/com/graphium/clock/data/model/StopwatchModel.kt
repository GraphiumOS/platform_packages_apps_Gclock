package com.graphium.clock.data.model

data class StopwatchModel(
    var elapsedTimeMillis: Long = 0L,
    var isRunning: Boolean = false,
    val laps: MutableList<LapModel> = mutableListOf()
)

data class LapModel(
    val lapNumber: Int,
    val lapTimeMillis: Long,
    val totalTimeMillis: Long
)
