package com.fueltracker.util

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import top.yukonga.miuix.kmp.basic.SnackbarDuration

data class AppSnackbarMessage(
    val message: String,
    val duration: SnackbarDuration
)

object AppSnackbar {
    private val _messages = MutableSharedFlow<AppSnackbarMessage>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val messages = _messages.asSharedFlow()

    fun show(
        message: String,
        duration: SnackbarDuration = SnackbarDuration.Short
    ) {
        if (message.isNotBlank()) {
            _messages.tryEmit(AppSnackbarMessage(message, duration))
        }
    }
}
