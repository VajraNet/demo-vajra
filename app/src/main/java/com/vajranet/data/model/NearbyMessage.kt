package com.vajranet.data.model

data class NearbyMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val type: MessageType,
    val content: String,
    val timestamp: Long,
    val isMine: Boolean,
    val status: DeliveryStatus = DeliveryStatus.DELIVERED
)
