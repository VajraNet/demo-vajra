package com.vajranet.data.model

import kotlinx.serialization.Serializable

@Serializable
data class NearbyMessagePayload(
    val id: String,
    val senderId: String,
    val senderName: String,
    val type: MessageType,
    val content: String,
    val timestamp: Long,
    val hops: Int = 0,
    val maxHops: Int = 5,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val refId: String? = null,
    val senderBattery: Int? = null,
    val senderNetworkStatus: String? = null
)
