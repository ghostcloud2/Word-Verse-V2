package com.wordverse.game

import androidx.activity.ComponentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdOffer(activity: ComponentActivity, earned: (String) -> Unit) {
    val state = MutableStateFlow(AdState(message = "Optional video is unavailable.")).asStateFlow()
    fun watch() = Unit
    fun privacyOptions() = Unit
    fun leaveOffer() = Unit
    fun close() = Unit
}
