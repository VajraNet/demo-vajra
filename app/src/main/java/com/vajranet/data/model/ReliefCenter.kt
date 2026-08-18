package com.vajranet.data.model

data class ReliefCenter(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val suppliesSummary: String? = "Drinking Water, Ration Kits, First-Aid Kits, Blankets",
    val status: String = "OPEN",
    val contactPhone: String? = "+91 94444 33221",
    val distanceKm: Double = 0.0
)
