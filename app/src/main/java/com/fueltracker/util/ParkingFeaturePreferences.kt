package com.fueltracker.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** 持久化停车记录功能开关，并向 Compose 暴露可观察状态。 */
object ParkingFeaturePreferences {

    private const val PREFS_NAME = "parking_feature_prefs"
    private const val KEY_ENABLED = "parking_feature_enabled"

    var isEnabled by mutableStateOf(false)
        private set

    fun init(context: Context) {
        isEnabled = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        isEnabled = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean(KEY_ENABLED, enabled)
            }
    }
}
