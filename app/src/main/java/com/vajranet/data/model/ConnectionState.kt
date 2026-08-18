package com.vajranet.data.model

enum class ConnectionState {
    IDLE,
    SEARCHING,
    DEVICE_FOUND,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    ERROR
}
