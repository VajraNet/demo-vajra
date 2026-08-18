package com.vajranet.data.nearby

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.telephony.TelephonyManager
import com.vajranet.data.model.VictimNetworkStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NetworkMonitor(private val context: Context) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val _isInternetAvailable = MutableStateFlow(checkCurrentInternetState())
    val isInternetAvailable: StateFlow<Boolean> = _isInternetAvailable.asStateFlow()

    private val _victimNetworkStatus = MutableStateFlow(evaluateVictimNetworkStatus())
    val victimNetworkStatus: StateFlow<VictimNetworkStatus> = _victimNetworkStatus.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateNetworkStates()
        }

        override fun onLost(network: Network) {
            updateNetworkStates()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            updateNetworkStates()
        }
    }

    init {
        try {
            val request = NetworkRequest.Builder().build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
        } catch (e: Exception) {
            // fallback
        }
    }

    private fun updateNetworkStates() {
        val internet = checkCurrentInternetState()
        _isInternetAvailable.value = internet
        _victimNetworkStatus.value = evaluateVictimNetworkStatus()
    }

    private fun checkCurrentInternetState(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun evaluateVictimNetworkStatus(): VictimNetworkStatus {
        val activeNetwork = connectivityManager.activeNetwork
        val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }

        val hasValidatedInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        if (hasValidatedInternet) {
            return VictimNetworkStatus.INTERNET_CONNECTED
        }

        // Check if device has a connected cellular network / carrier registration without internet
        val hasCellularTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val isSimReady = telephonyManager?.simState == TelephonyManager.SIM_STATE_READY
        val hasCellularNetworkType = try {
            telephonyManager?.networkType != TelephonyManager.NETWORK_TYPE_UNKNOWN
        } catch (e: Exception) {
            false
        }

        if (hasCellularTransport || (isSimReady && hasCellularNetworkType)) {
            return VictimNetworkStatus.CELLULAR_NO_INTERNET
        }

        return VictimNetworkStatus.NO_CELLULAR_NO_INTERNET
    }
}
