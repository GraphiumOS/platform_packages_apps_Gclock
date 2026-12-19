package com.graphium.clock.data

import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager

/**
 * SharedPreferences in device-protected storage, so that alarms and timers can be loaded and
 * rescheduled at LOCKED_BOOT_COMPLETED, before the user unlocks the device after a reboot.
 * Credential-encrypted preferences are unavailable then, and reading them throws.
 *
 * Preferences written by earlier versions to credential-encrypted storage are moved over the
 * first time they are opened while the user is unlocked.
 */
object Prefs {
    private val migrated = mutableSetOf<String>()

    fun get(context: Context, name: String): SharedPreferences {
        val deContext = context.createDeviceProtectedStorageContext()
        synchronized(migrated) {
            if (name !in migrated) {
                val um = context.getSystemService(UserManager::class.java)
                if (um == null || um.isUserUnlocked) {
                    // A no-op when there is nothing to move.
                    deContext.moveSharedPreferencesFrom(context, name)
                    migrated += name
                }
            }
        }
        return deContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    }
}
