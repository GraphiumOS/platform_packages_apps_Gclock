package com.graphium.clock.util

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.graphium.clock.data.model.TimerModel

object TimerPersistence {
    private const val PREFS_NAME = "timer_prefs"
    private const val KEY_TIMERS = "timers"

    fun saveTimers(context: Context, timers: List<TimerModel>) {
        val prefs = com.graphium.clock.data.Prefs.get(context, PREFS_NAME)
        val json = Gson().toJson(timers)
        prefs.edit().putString(KEY_TIMERS, json).apply()
    }

    fun loadTimers(context: Context): List<TimerModel> {
        val prefs = com.graphium.clock.data.Prefs.get(context, PREFS_NAME)
        val json = prefs.getString(KEY_TIMERS, null) ?: return emptyList()
        val type = object : TypeToken<List<TimerModel>>() {}.type
        return try {
            Gson().fromJson(json, type)
        } catch (e: Exception) {
            emptyList()
        }
    }
}