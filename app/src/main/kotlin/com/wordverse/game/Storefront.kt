package com.wordverse.game

data class Offer(val id: String, val title: String, val price: String)
data class Storefront(
    val enabled: Boolean = false,
    val signedIn: Boolean = false,
    val busy: Boolean = false,
    val message: String = "This build has no verified Play purchase service.",
    val offers: List<Offer> = emptyList()
)
