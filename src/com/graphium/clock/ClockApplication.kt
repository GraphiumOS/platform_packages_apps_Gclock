package com.graphium.clock

import android.app.Application
import com.google.android.material.color.DynamicColors
import com.graphium.clock.data.AlarmManager
import com.graphium.clock.data.ClockManager
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.data.TimerManager

class ClockApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize managers
        SettingsManager.init(this)
        ClockManager.init(this)
        AlarmManager.init(this)
        TimerManager.restore(this)
        
        // Apply dynamic colors
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}