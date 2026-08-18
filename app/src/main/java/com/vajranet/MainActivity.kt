package com.vajranet

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.vajranet.data.model.NavigationTab
import com.vajranet.data.model.SosStage
import com.vajranet.service.VajraRelayService
import com.vajranet.ui.components.BottomNavBar
import com.vajranet.ui.components.DiagnosticsSheet
import com.vajranet.ui.components.SosStatusDialog
import com.vajranet.ui.components.VajraAIChatSheet
import com.vajranet.ui.components.VajraAIFab
import com.vajranet.ui.screens.AlertsFeedScreen
import com.vajranet.ui.screens.ChatScreen
import com.vajranet.ui.screens.HomeScreen
import com.vajranet.ui.screens.LoginScreen
import com.vajranet.ui.screens.MeshScreen
import com.vajranet.ui.screens.NearbyHelpScreen
import com.vajranet.ui.screens.PermissionScreen
import com.vajranet.ui.screens.ProfileScreen
import com.vajranet.ui.screens.ReportIncidentDialog
import com.vajranet.ui.theme.VajraNetTheme
import com.vajranet.viewmodel.VajraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val viewModel: VajraViewModel by viewModels()
    private var hasPermissions by mutableStateOf(false)
    private var isChatOpen by mutableStateOf(false)
    private var isVajraAiOpen by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        hasPermissions = allGranted
        if (allGranted) {
            Log.i("VajraMain", "All required permissions granted.")
            viewModel.startLocation()
            viewModel.startPeerDiscovery()
            startRelayService()
        } else {
            Log.w("VajraMain", "Some required permissions were denied.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkPermissions()

        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsState()

            VajraNetTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val currentTab by viewModel.currentTab.collectAsState()
                    val nearbyHelpSubTab by viewModel.nearbyHelpSubTab.collectAsState()
                    val connectionState by viewModel.connectionState.collectAsState()
                    val discoveredDevices by viewModel.discoveredDevices.collectAsState()
                    val connectedDevice by viewModel.connectedDevice.collectAsState()
                    val messages by viewModel.messages.collectAsState()
                    val isInternetAvailable by viewModel.isInternetAvailable.collectAsState()
                    val victimNetworkStatus by viewModel.victimNetworkStatus.collectAsState()
                    val batteryPercentage by viewModel.batteryPercentage.collectAsState()
                    val isCharging by viewModel.isCharging.collectAsState()
                    val showDiagnostics by viewModel.showDiagnostics.collectAsState()
                    val showReportIncident by viewModel.showReportIncidentDialog.collectAsState()
                    val sentCount by viewModel.sentCount.collectAsState()
                    val receivedCount by viewModel.receivedCount.collectAsState()
                    val totalBytes by viewModel.totalBytes.collectAsState()
                    val sosTrackingState by viewModel.sosTrackingState.collectAsState()
                    val currentLocation by viewModel.currentLocation.collectAsState()

                    val shelters by viewModel.shelters.collectAsState()
                    val hospitals by viewModel.hospitals.collectAsState()
                    val reliefCenters by viewModel.reliefCenters.collectAsState()
                    val alertFeed by viewModel.alertFeed.collectAsState()
                    val emergencyContacts by viewModel.emergencyContacts.collectAsState()
                    val userProfile by viewModel.userProfile.collectAsState()
                    val isOfflineMapDownloaded by viewModel.isOfflineMapDownloaded.collectAsState()
                    val isMapDownloading by viewModel.isMapDownloading.collectAsState()
                    val mapDownloadProgress by viewModel.mapDownloadProgress.collectAsState()
                    val isLoggedIn by viewModel.isLoggedIn.collectAsState()

                    if (!hasPermissions) {
                        PermissionScreen(
                            onRequestPermissions = { requestRequiredPermissions() }
                        )
                    } else if (!isLoggedIn) {
                        LoginScreen(
                            onLoginSuccess = { name, phone, isAnonymous ->
                                viewModel.loginUser(name, phone, isAnonymous)
                            }
                        )
                    } else if (isChatOpen) {
                        ChatScreen(
                            peerDevice = connectedDevice,
                            messages = messages,
                            onSendMessage = { text -> viewModel.sendTextMessage(text) },
                            onSendSos = { viewModel.triggerDirectSos() },
                            onDisconnect = {
                                viewModel.disconnect()
                                isChatOpen = false
                            },
                            onBackClick = { isChatOpen = false }
                        )
                    } else {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets(0.dp),
                            bottomBar = {
                                BottomNavBar(
                                    selectedTab = currentTab,
                                    onTabSelected = { tab -> viewModel.switchTab(tab) }
                                )
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                when (currentTab) {
                                    NavigationTab.HOME -> {
                                        HomeScreen(
                                            connectionState = connectionState,
                                            connectedDevice = connectedDevice,
                                            userId = userProfile.userId,
                                            victimNetworkStatus = victimNetworkStatus,
                                            batteryPercentage = batteryPercentage,
                                            isCharging = isCharging,
                                            isInternetAvailable = isInternetAvailable,
                                            onDirectSosClick = { viewModel.triggerDirectSos() },
                                            onDirectSmsClick = { sendDirectSmsToNearestTrustedDevice(currentLocation.first, currentLocation.second, userProfile.name) },
                                            onFindSheltersClick = { viewModel.switchTab(NavigationTab.NEARBY_HELP, 1) },
                                            onHospitalsClick = { viewModel.switchTab(NavigationTab.NEARBY_HELP, 2) },
                                            onReliefDepotsClick = { viewModel.switchTab(NavigationTab.NEARBY_HELP, 3) },
                                            onReportHazardClick = { viewModel.openReportIncidentDialog() },
                                            onDialEmergencyNumber = { number -> dialPhoneNumber(number) }
                                        )
                                    }
                                    NavigationTab.NEARBY_HELP -> {
                                        NearbyHelpScreen(
                                            userLat = currentLocation.first,
                                            userLon = currentLocation.second,
                                            selectedSubTab = nearbyHelpSubTab,
                                            onSubTabSelected = { index -> viewModel.setNearbyHelpSubTab(index) },
                                            shelters = shelters,
                                            hospitals = hospitals,
                                            reliefCenters = reliefCenters,
                                            isOfflineMapDownloaded = isOfflineMapDownloaded,
                                            isMapDownloading = isMapDownloading,
                                            mapDownloadProgress = mapDownloadProgress,
                                            onDownloadMapClick = { viewModel.downloadOfflineMap() },
                                            onRefresh = { viewModel.refreshAllBackendData() },
                                            onDialPhone = { number -> dialPhoneNumber(number) }
                                        )
                                    }
                                    NavigationTab.MESH -> {
                                        MeshScreen(
                                            connectionState = connectionState,
                                            discoveredDevices = discoveredDevices,
                                            connectedDevice = connectedDevice,
                                            userId = userProfile.userId,
                                            victimNetworkStatus = victimNetworkStatus,
                                            batteryPercentage = batteryPercentage,
                                            isCharging = isCharging,
                                            onConnectClick = { device -> viewModel.connectDevice(device) },
                                            onOpenChatClick = { isChatOpen = true },
                                            onRescanClick = { viewModel.rescan() },
                                            onDirectSosClick = { viewModel.triggerDirectSos() },
                                            onDiagnosticsClick = { viewModel.toggleDiagnostics() }
                                        )
                                    }
                                    NavigationTab.ALERTS -> {
                                        AlertsFeedScreen(
                                            feedItems = alertFeed,
                                            onRefresh = { viewModel.refreshAllBackendData() }
                                        )
                                    }
                                    NavigationTab.PROFILE -> {
                                        ProfileScreen(
                                            userProfile = userProfile.copy(
                                                latitude = currentLocation.first,
                                                longitude = currentLocation.second,
                                                batteryPercentage = batteryPercentage
                                            ),
                                            emergencyContacts = emergencyContacts,
                                            isInternetAvailable = isInternetAvailable,
                                            isDarkTheme = isDarkTheme,
                                            onToggleTheme = { viewModel.toggleDarkTheme() },
                                            onAddEmergencyContact = { n, p, r -> viewModel.addEmergencyContact(n, p, r) },
                                            onDeleteEmergencyContact = { id -> viewModel.deleteEmergencyContact(id) },
                                            onDialNumber = { number -> dialPhoneNumber(number) },
                                            onLogout = { viewModel.logout() }
                                        )
                                    }
                                }

                                // Floating VajraAI Emergency Button
                                VajraAIFab(
                                    onClick = { isVajraAiOpen = true },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 16.dp, bottom = 16.dp)
                                )
                            }
                        }

                        // VajraAI Emergency Chat Sheet Modal
                        if (isVajraAiOpen) {
                            VajraAIChatSheet(
                                userLat = currentLocation.first,
                                userLon = currentLocation.second,
                                userId = userProfile.userId,
                                onDismiss = { isVajraAiOpen = false },
                                onNavigateToShelters = {
                                    isVajraAiOpen = false
                                    viewModel.switchTab(NavigationTab.NEARBY_HELP, 1)
                                },
                                onTriggerSos = {
                                    isVajraAiOpen = false
                                    viewModel.triggerDirectSos()
                                }
                            )
                        }

                        // Live Victim SOS Tracking Dialog
                        if (sosTrackingState.stage != SosStage.IDLE) {
                            SosStatusDialog(
                                trackingState = sosTrackingState,
                                onDismiss = { viewModel.dismissSosTracking() }
                            )
                        }

                        // Report Incident Dialog
                        if (showReportIncident) {
                            ReportIncidentDialog(
                                onDismiss = { viewModel.dismissReportIncidentDialog() },
                                onSubmit = { title, desc, type, sev, imageUri ->
                                    viewModel.reportDisasterIncident(title, desc, type, sev, imageUri)
                                }
                            )
                        }

                        // Diagnostics Bottom Sheet
                        if (showDiagnostics) {
                            DiagnosticsSheet(
                                connectionState = connectionState,
                                discoveredCount = discoveredDevices.size,
                                sentCount = sentCount,
                                receivedCount = receivedCount,
                                totalBytes = totalBytes,
                                isInternetAvailable = isInternetAvailable,
                                victimNetworkStatus = victimNetworkStatus,
                                batteryPercentage = batteryPercentage,
                                isCharging = isCharging,
                                isOfflineMapDownloaded = isOfflineMapDownloaded,
                                onDismiss = { viewModel.dismissDiagnostics() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasPermissions) {
            viewModel.startLocation()
            viewModel.startPeerDiscovery()
            startRelayService()
        }
        viewModel.refreshAllBackendData()
    }

    private fun startRelayService() {
        try {
            VajraRelayService.startService(this)
        } catch (e: Exception) {
            Log.w("VajraMain", "Relay Service startup note: ${e.message}")
        }
    }

    private fun sendDirectSmsToNearestTrustedDevice(lat: Double, lon: Double, userName: String) {
        lifecycleScope.launch {
            val localNumbers = withContext(Dispatchers.IO) {
                viewModel.getLocalTrustedSmsNumbers()
            }
            val primaryNumber = if (localNumbers.isNotEmpty()) localNumbers.first() else "112"
            val numbersJoined = localNumbers.joinToString(";")
            val messageId = UUID.randomUUID().toString()

            val smsBody = """
🚨 VAJRANET EMERGENCY SOS
From: ${if (userName.isNotBlank()) userName else "Citizen"}
Urgency: CRITICAL
GPS: $lat, $lon
Map: https://maps.google.com/?q=$lat,$lon
Link: https://vajranet-backoffice.onrender.com/api/v1/sos/$messageId
Notes: Immediate disaster dispatch requested.
            """.trimIndent()

            try {
                val smsUri = Uri.parse("smsto:${if (numbersJoined.isNotBlank()) numbersJoined else primaryNumber}")
                val smsIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                    putExtra("sms_body", smsBody)
                    putExtra("address", numbersJoined)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(smsIntent)
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Could not open SMS app: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun dialPhoneNumber(phoneNumber: String) {
        try {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(dialIntent)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open phone dialer: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun checkPermissions() {
        val required = getRequiredPermissions()
        val allGranted = required.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        hasPermissions = allGranted
        if (allGranted) {
            viewModel.startLocation()
            startRelayService()
        }
    }

    private fun requestRequiredPermissions() {
        permissionLauncher.launch(getRequiredPermissions())
    }

    private fun getRequiredPermissions(): Array<String> {
        val list = mutableListOf<String>()
        list.add(Manifest.permission.ACCESS_FINE_LOCATION)
        list.add(Manifest.permission.ACCESS_COARSE_LOCATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_SCAN)
            list.add(Manifest.permission.BLUETOOTH_ADVERTISE)
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }
}
