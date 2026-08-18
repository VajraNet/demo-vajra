package com.vajranet.data.model

import kotlinx.serialization.Serializable

@Serializable
data class EmergencyContact(
    val id: String = "",
    val name: String,
    val phone: String,
    val relation: String? = null
)
