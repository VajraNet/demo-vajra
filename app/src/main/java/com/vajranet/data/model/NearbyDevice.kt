package com.vajranet.data.model

data class NearbyDevice(
    val endpointId: String,
    val name: String,
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val batteryPercentage: Int = 100,
    val networkStatus: VictimNetworkStatus = VictimNetworkStatus.NO_CELLULAR_NO_INTERNET
)
