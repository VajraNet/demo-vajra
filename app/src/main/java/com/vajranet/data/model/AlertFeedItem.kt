package com.vajranet.data.model

data class AlertFeedItem(
    val id: String,
    val category: String, // "LIVE_SOS", "BROADCAST", "INCIDENT", "SHELTER", "RELIEF"
    val title: String,
    val message: String,
    val severity: String = "HIGH", // "LOW", "MEDIUM", "HIGH", "CRITICAL"
    val timestamp: Long = System.currentTimeMillis(),
    val location: String? = null,
    val author: String? = null
)
