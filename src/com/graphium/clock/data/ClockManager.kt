package com.graphium.clock.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.graphium.clock.data.model.WorldClockModel

object ClockManager {
    private const val PREF_NAME = "clock_prefs"
    private const val KEY_WORLD_CLOCKS = "world_clocks"
    
    private var worldClocks = mutableListOf<WorldClockModel>()
    private var listener: ClockListener? = null
    private val gson = Gson()

    interface ClockListener {
        fun onWorldClocksUpdated(clocks: List<WorldClockModel>)
    }

    fun init(context: Context) {
        val prefs = Prefs.get(context, PREF_NAME)
        val json = prefs.getString(KEY_WORLD_CLOCKS, null)
        if (json != null) {
            val type = object : TypeToken<List<WorldClockModel>>() {}.type
            worldClocks = gson.fromJson<MutableList<WorldClockModel>>(json, type) ?: mutableListOf()
        }
    }

    private fun saveClocks(context: Context) {
        val prefs = Prefs.get(context, PREF_NAME)
        val json = gson.toJson(worldClocks)
        prefs.edit().putString(KEY_WORLD_CLOCKS, json).apply()
    }

    fun setListener(listener: ClockListener?) {
        this.listener = listener
        listener?.onWorldClocksUpdated(worldClocks.toList())
    }

    fun getWorldClocks(): List<WorldClockModel> = worldClocks.toList()

    fun addWorldClock(context: Context, city: String, timeZoneId: String) {
        if (worldClocks.none { it.timeZoneId == timeZoneId }) {
            worldClocks.add(WorldClockModel(city, timeZoneId))
            saveClocks(context)
            listener?.onWorldClocksUpdated(worldClocks.toList())
        }
    }

    fun removeWorldClock(context: Context, timeZoneId: String) {
        worldClocks.removeAll { it.timeZoneId == timeZoneId }
        saveClocks(context)
        listener?.onWorldClocksUpdated(worldClocks.toList())
    }
}
