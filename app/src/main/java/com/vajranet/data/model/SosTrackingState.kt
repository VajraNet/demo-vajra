package com.vajranet.data.model

enum class SosStage {
    IDLE,
    SENDING_DIRECT,
    BROADCASTING_MESH,
    RELAYED_VIA_GATEWAY,
    DELIVERED_TO_BACKEND,
    OFFICIALS_ACKNOWLEDGED
}

data class SosTrackingState(
    val stage: SosStage = SosStage.IDLE,
    val messageId: String? = null,
    val messageText: String? = null,
    val latitude: Double = 12.9716,
    val longitude: Double = 77.5946,
    val hopCount: Int = 0,
    val gatewayNodeName: String? = null,
    val timestamp: Long = 0L,
    val statusDetail: String = ""
)
