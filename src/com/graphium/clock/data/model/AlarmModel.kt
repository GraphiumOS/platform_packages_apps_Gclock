package com.graphium.clock.data.model

data class AlarmModel(
    val id: Long = System.currentTimeMillis(),
    var hour: Int,
    var minute: Int,
    var isEnabled: Boolean = true,
    var label: String = "",
    var daysOfWeek: MutableList<Int> = mutableListOf(), // 1 = Sunday, 2 = Monday, etc.
    var scheduledDate: Long? = null, // Specific date if not repeating
    var pauseStartDate: Long? = null,
    var pauseEndDate: Long? = null,
    var soundUri: String? = null,
    var soundName: String = "Default",
    var isVibrate: Boolean = true,
    var isFlash: Boolean = false,
    var silenceAfter: Int = 3,
    var repeatMissed: String = "5 times",
    var gradualVolume: Boolean = false,
    /** A repeating alarm doesn't ring before this time: its next occurrence was skipped. */
    var skipUntil: Long? = null,
    /** The group the alarm is listed under; null or blank when it has none (and for old alarms). */
    var group: String? = null
) {
    /** The group name without surrounding spaces, or "" when the alarm is in no group. */
    fun groupName(): String = group?.trim().orEmpty()

    fun getFormattedTime(): String {
        val h = if (hour % 12 == 0) 12 else hour % 12
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format("%d:%02d %s", h, minute, amPm)
    }

    fun getActiveDaysString(): String {
        if (daysOfWeek.isEmpty()) return "Once"
        if (daysOfWeek.size == 7) return "Every day"
        
        val dayNames = listOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        return daysOfWeek.sorted().joinToString(", ") { dayNames[it] }
    }
}
