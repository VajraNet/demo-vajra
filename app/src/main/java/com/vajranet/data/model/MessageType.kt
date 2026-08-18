package com.vajranet.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class MessageType {
    TEXT,
    SOS,
    GATEWAY_ACK,
    HEARTBEAT
}
