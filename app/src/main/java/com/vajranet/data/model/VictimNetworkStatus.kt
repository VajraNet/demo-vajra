package com.vajranet.data.model

enum class VictimNetworkStatus {
    INTERNET_CONNECTED,         // Active validated Internet (Wi-Fi / Cellular Data)
    CELLULAR_NO_INTERNET,       // Cellular network registered/bars present, but data/internet fails
    NO_CELLULAR_NO_INTERNET     // No cellular signal & No Internet (Pure P2P radio mesh)
}
