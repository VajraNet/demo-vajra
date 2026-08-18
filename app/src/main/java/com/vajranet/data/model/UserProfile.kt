package com.vajranet.data.model

data class UserProfile(
    val userId: String,
    val name: String,
    val phone: String,
    val role: String = "CITIZEN",
    val isAnonymous: Boolean = false,
    val deviceNodeId: String,
    val latitude: Double = 12.9716,
    val longitude: Double = 77.5946,
    val batteryPercentage: Int = 92
)
