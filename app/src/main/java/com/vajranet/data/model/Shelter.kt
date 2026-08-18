package com.vajranet.data.model

data class Shelter(
    val id: String,
    val name: String,
    val description: String? = null,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val capacity: Int = 100,
    val occupied: Int = 0,
    val availableCapacity: Int = 100,
    val status: String = "ACTIVE",
    val distanceKm: Double = 0.0,
    val contactPhone: String = "+91 98765 43210"
)
