package com.vajranet.data.model

data class IncidentReport(
    val id: String,
    val title: String,
    val description: String,
    val type: String, // "FLOOD", "FIRE", "LANDSLIDE", "COLLAPSE", "MEDICAL", "HAZARD"
    val latitude: Double,
    val longitude: Double,
    val severity: String = "HIGH", // "LOW", "MEDIUM", "HIGH", "CRITICAL"
    val status: String = "REPORTED",
    val mediaUrls: List<String> = emptyList(),
    val imageUri: String? = null,
    val createdAt: String? = null
)
