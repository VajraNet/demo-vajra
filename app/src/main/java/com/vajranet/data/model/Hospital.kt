package com.vajranet.data.model

data class Hospital(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val phone: String? = null,
    val totalBeds: Int = 120,
    val icuBeds: Int = 24,
    val availableIcu: Int = 8,
    val oxygenAvailable: Boolean = true,
    val status: String = "OPERATIONAL",
    val distanceKm: Double = 0.0
)
