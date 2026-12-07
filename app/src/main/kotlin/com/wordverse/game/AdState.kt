package com.wordverse.game

data class AdState(
    val busy: Boolean = false,
    val showPrivacy: Boolean = false,
    val message: String = "Available only on devices that can request Google test ads."
)
