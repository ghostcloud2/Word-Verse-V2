package com.wordverse.game

import androidx.activity.ComponentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class CloudStore(activity: ComponentActivity) {
    val state = MutableStateFlow(Storefront()).asStateFlow()
    fun signIn() = Unit
    fun buy(id: String) = Unit
    fun restore() = Unit
    fun close() = Unit
}
