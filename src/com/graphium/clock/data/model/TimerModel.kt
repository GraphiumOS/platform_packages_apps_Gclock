package com.graphium.clock.data.model

data class TimerModel(
    val id: Long = System.currentTimeMillis(),
    var totalTimeMillis: Long,
    var remainingTimeMillis: Long,
    var isRunning: Boolean = true,
    var isFinished: Boolean = false,
    var label: String = "Label",
    /** Wall clock time at which a running timer reaches zero. */
    var endTimeMillis: Long = 0L
)