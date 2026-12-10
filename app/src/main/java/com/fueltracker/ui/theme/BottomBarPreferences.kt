package com.fueltracker.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

object BottomBarPreferences {

    private const val PREFS_NAME = "appearance_prefs"
    private const val KEY_IS_FLOATING = "bottom_bar_floating"

    var isFloating by mutableStateOf(true)
        private set

    fun init(context: Context) {
        isFloating = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_IS_FLOATING, true)
    }

    fun setFloating(context: Context, value: Boolean) {
        isFloating = value
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean(KEY_IS_FLOATING, value)
            }
    }
}
