package com.vajranet.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vajranet.data.local.SessionManager
import com.vajranet.data.location.VajraLocationManager
import com.vajranet.data.model.AlertFeedItem
import com.vajranet.data.model.Announcement
import com.vajranet.data.model.ConnectionState
import com.vajranet.data.model.EmergencyContact
import com.vajranet.data.model.Hospital
import com.vajranet.data.model.IncidentReport
import com.vajranet.data.model.MessageType
import com.vajranet.data.model.NavigationTab
import com.vajranet.data.model.NearbyDevice
import com.vajranet.data.model.NearbyMessage
import com.vajranet.data.model.ReliefCenter
import com.vajranet.data.model.Shelter
import com.vajranet.data.model.SosTrackingState
import com.vajranet.data.model.UserProfile
import com.vajranet.data.model.VictimNetworkStatus
import com.vajranet.data.nearby.NearbyConnectionManager
import com.vajranet.data.remote.VajraBackendClient
import com.vajranet.data.system.BatteryMonitor
import com.vajranet.utils.VajraIdGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class VajraViewModel(application: Application) : AndroidViewModel(application) {

    val nearbyManager = NearbyConnectionManager.getInstance(application.applicationContext)
    val networkMonitor = nearbyManager.networkMonitor
    val sessionManager = SessionManager(application.applicationContext)
    val backendClient = VajraBackendClient()
    val locationManager = VajraLocationManager(application.applicationContext)
    val batteryMonitor = BatteryMonitor(application.applicationContext)

    // Live GPS Location
    val currentLocation: StateFlow<Pair<Double, Double>> = locationManager.currentLocation

    // Live Battery State
    val batteryPercentage: StateFlow<Int> = batteryMonitor.batteryPercentage
    val isCharging: StateFlow<Boolean> = batteryMonitor.isCharging

    // Live Network Triage State
    val isInternetAvailable: StateFlow<Boolean> = networkMonitor.isInternetAvailable
    val victimNetworkStatus: StateFlow<VictimNetworkStatus> = networkMonitor.victimNetworkStatus

    // Navigation state
    private val _currentTab = MutableStateFlow(NavigationTab.HOME)
    val currentTab: StateFlow<NavigationTab> = _currentTab.asStateFlow()

    private val _nearbyHelpSubTab = MutableStateFlow(0) // 0: Map, 1: Shelters, 2: Hospitals, 3: Relief
    val nearbyHelpSubTab: StateFlow<Int> = _nearbyHelpSubTab.asStateFlow()

    // Mesh flows
    val connectionState: StateFlow<ConnectionState> = nearbyManager.connectionState
    val discoveredDevices: StateFlow<List<NearbyDevice>> = nearbyManager.discoveredDevices
    val connectedDevice: StateFlow<NearbyDevice?> = nearbyManager.connectedDevice
    val messages: StateFlow<List<NearbyMessage>> = nearbyManager.messages
    val sentCount: StateFlow<Int> = nearbyManager.sentMessageCount
    val receivedCount: StateFlow<Int> = nearbyManager.receivedMessageCount
    val totalBytes: StateFlow<Long> = nearbyManager.totalBytesTransferred
    val sosTrackingState: StateFlow<SosTrackingState> = nearbyManager.sosTrackingState

    // Live Backend Database Resource Flows
    private val _shelters = MutableStateFlow<List<Shelter>>(emptyList())
    val shelters: StateFlow<List<Shelter>> = _shelters.asStateFlow()

    private val _hospitals = MutableStateFlow<List<Hospital>>(emptyList())
    val hospitals: StateFlow<List<Hospital>> = _hospitals.asStateFlow()

    private val _reliefCenters = MutableStateFlow<List<ReliefCenter>>(emptyList())
    val reliefCenters: StateFlow<List<ReliefCenter>> = _reliefCenters.asStateFlow()

    private val _incidents = MutableStateFlow<List<IncidentReport>>(emptyList())
    val incidents: StateFlow<List<IncidentReport>> = _incidents.asStateFlow()

    private val _announcements = MutableStateFlow<List<Announcement>>(emptyList())
    val announcements: StateFlow<List<Announcement>> = _announcements.asStateFlow()

    private val _alertFeed = MutableStateFlow<List<AlertFeedItem>>(emptyList())
    val alertFeed: StateFlow<List<AlertFeedItem>> = _alertFeed.asStateFlow()

    private val _emergencyContacts = MutableStateFlow<List<EmergencyContact>>(emptyList())
    val emergencyContacts: StateFlow<List<EmergencyContact>> = _emergencyContacts.asStateFlow()

    private val _userProfile = MutableStateFlow(
        sessionManager.getUserProfile(batteryMonitor.readCurrentBatteryPercentage())
    )
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _isOfflineMapDownloaded = MutableStateFlow(sessionManager.isOfflineMapDownloaded())
    val isOfflineMapDownloaded: StateFlow<Boolean> = _isOfflineMapDownloaded.asStateFlow()

    private val _isMapDownloading = MutableStateFlow(false)
    val isMapDownloading: StateFlow<Boolean> = _isMapDownloading.asStateFlow()

    private val _mapDownloadProgress = MutableStateFlow(0f)
    val mapDownloadProgress: StateFlow<Float> = _mapDownloadProgress.asStateFlow()

    private val _showDiagnostics = MutableStateFlow(false)
    val showDiagnostics: StateFlow<Boolean> = _showDiagnostics.asStateFlow()

    private val _showReportIncidentDialog = MutableStateFlow(false)
    val showReportIncidentDialog: StateFlow<Boolean> = _showReportIncidentDialog.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(sessionManager.isLoggedIn())
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(sessionManager.isDarkMode())
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    fun toggleDarkTheme() {
        val newTheme = !_isDarkTheme.value
        _isDarkTheme.value = newTheme
        sessionManager.setDarkMode(newTheme)
    }

    fun setDarkTheme(isDark: Boolean) {
        _isDarkTheme.value = isDark
        sessionManager.setDarkMode(isDark)
    }

    init {
        loadDefaultEmergencyContacts()
        locationManager.startLocationUpdates()
        syncBackendIdentity()

        // Observe battery changes and update profile
        viewModelScope.launch {
            batteryPercentage.collect { pct ->
                _userProfile.value = _userProfile.value.copy(batteryPercentage = pct)
            }
        }

        // Bandwidth-optimized auto-polling loop (every 35 seconds) when internet is active
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                if (networkMonitor.isInternetAvailable.value) {
                    refreshAllBackendData()
                }
                delay(35000)
            }
        }
    }

    fun startLocation() {
        locationManager.startLocationUpdates()
    }

    private fun syncBackendIdentity() {
        viewModelScope.launch(Dispatchers.IO) {
            val (lat, lon) = currentLocation.value
            val currentId = sessionManager.getUserId()
            val profile = sessionManager.getUserProfile(batteryPercentage.value)
            val backendId = backendClient.fetchOrRegisterBackendUserId(
                deviceId = currentId,
                name = profile.name,
                phone = profile.phone,
                batteryLevel = batteryPercentage.value,
                lat = lat,
                lon = lon
            )
            if (backendId.isNotBlank() && backendId != currentId && VajraIdGenerator.isValidVajraId(backendId)) {
                sessionManager.setUserId(backendId)
                _userProfile.value = sessionManager.getUserProfile(batteryPercentage.value)
            }
        }
    }

    fun switchTab(tab: NavigationTab, subTab: Int = 0) {
        _currentTab.value = tab
        if (tab == NavigationTab.NEARBY_HELP) {
            _nearbyHelpSubTab.value = subTab
        }
        refreshAllBackendData()
    }

    fun setNearbyHelpSubTab(index: Int) {
        _nearbyHelpSubTab.value = index
        refreshAllBackendData()
    }

    fun refreshAllBackendData() {
        val (lat, lon) = currentLocation.value
        viewModelScope.launch(Dispatchers.IO) {
            val sh = backendClient.getShelters(lat, lon, radiusKm = 15.0)
            val ho = backendClient.getHospitals(lat, lon, radiusKm = 15.0)
            val re = backendClient.getReliefCenters(lat, lon, radiusKm = 15.0)
            val inc = backendClient.getIncidents()
            val ann = backendClient.getAnnouncements()
            val activeSos = backendClient.getActiveSosList()

            _shelters.value = sh
            _hospitals.value = ho
            _reliefCenters.value = re
            _incidents.value = inc
            _announcements.value = ann

            // Build dynamic live unified disaster feed from real database entries
            val feed = mutableListOf<AlertFeedItem>()

            // 1. Real Active Citizen SOS signals from DB
            for (s in activeSos) {
                val sId = s.optString("id", "SOS-${UUID.randomUUID().toString().take(6)}")
                val msg = s.optString("message", "Emergency distress signal dispatch requested")
                val sev = s.optString("severity", "CRITICAL")
                val sLat = s.optDouble("latitude", lat)
                val sLon = s.optDouble("longitude", lon)
                val status = s.optString("status", "ACTIVE")
                feed.add(
                    AlertFeedItem(
                        id = sId,
                        category = "LIVE_SOS",
                        title = "🚨 LIVE CITIZEN SOS ($sev)",
                        message = "$msg • Status: $status",
                        severity = sev,
                        location = "Lat: ${String.format("%.4f", sLat)}, Lon: ${String.format("%.4f", sLon)}"
                    )
                )
            }

            // 2. Real Official Announcements
            for (a in ann) {
                feed.add(
                    AlertFeedItem(
                        id = a.id,
                        category = "BROADCAST",
                        title = a.title,
                        message = a.content,
                        severity = a.priority,
                        author = a.author
                    )
                )
            }

            // 3. Real Reported Hazards & Incidents
            for (i in inc) {
                feed.add(
                    AlertFeedItem(
                        id = i.id,
                        category = "INCIDENT",
                        title = "⚠️ ${i.type}: ${i.title}",
                        message = i.description,
                        severity = i.severity,
                        location = if (i.latitude != 0.0) "(${String.format("%.4f", i.latitude)}, ${String.format("%.4f", i.longitude)})" else null
                    )
                )
            }

            // 4. Real Nearby Shelters
            for (s in sh) {
                feed.add(
                    AlertFeedItem(
                        id = s.id,
                        category = "SHELTER",
                        title = "🏠 Shelter: ${s.name}",
                        message = "Capacity: ${s.availableCapacity} available • Address: ${s.address ?: "Safe Zone"} (${s.distanceKm} km)",
                        severity = "MEDIUM"
                    )
                )
            }

            // 5. Real Nearby Relief Depots
            for (r in re) {
                feed.add(
                    AlertFeedItem(
                        id = r.id,
                        category = "RELIEF",
                        title = "📦 Relief Center: ${r.name}",
                        message = "${r.suppliesSummary} • Status: ${r.status} (${r.distanceKm} km)",
                        severity = "LOW"
                    )
                )
            }

            _alertFeed.value = feed
        }
    }

    fun downloadOfflineMap() {
        if (_isMapDownloading.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isMapDownloading.value = true
            _mapDownloadProgress.value = 0.1f
            for (p in 2..10) {
                delay(200)
                _mapDownloadProgress.value = p / 10f
            }
            sessionManager.setOfflineMapDownloaded(true)
            _isOfflineMapDownloaded.value = true
            _isMapDownloading.value = false
        }
    }

    fun reportDisasterIncident(
        title: String,
        description: String,
        type: String,
        severity: String,
        imageUri: String? = null
    ) {
        val (lat, lon) = currentLocation.value
        viewModelScope.launch(Dispatchers.IO) {
            backendClient.reportIncident(title, description, type, lat, lon, severity)
            val newReport = IncidentReport(
                id = "INC-" + UUID.randomUUID().toString().take(6),
                title = title,
                description = description,
                type = type,
                latitude = lat,
                longitude = lon,
                severity = severity,
                imageUri = imageUri,
                createdAt = "Just now"
            )
            _incidents.value = listOf(newReport) + _incidents.value
            nearbyManager.sendMessage("🚨 HAZARD REPORT [$type]: $title. $description", MessageType.TEXT)
            _showReportIncidentDialog.value = false
            refreshAllBackendData()
        }
    }

    fun addEmergencyContact(name: String, phone: String, relation: String) {
        val newContact = EmergencyContact(
            id = UUID.randomUUID().toString(),
            name = name,
            phone = phone,
            relation = relation
        )
        val updated = _emergencyContacts.value + newContact
        _emergencyContacts.value = updated
        sessionManager.saveEmergencyContacts(updated)
    }

    fun deleteEmergencyContact(id: String) {
        val updated = _emergencyContacts.value.filterNot { it.id == id }
        _emergencyContacts.value = updated
        sessionManager.saveEmergencyContacts(updated)
    }

    private fun loadDefaultEmergencyContacts() {
        _emergencyContacts.value = sessionManager.getEmergencyContacts()
    }

    fun getLocalTrustedSmsNumbers(): List<String> {
        return sessionManager.getPrimaryTrustedSmsNumbers()
    }

    fun loginUser(name: String, phone: String, isAnonymous: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val (lat, lon) = currentLocation.value
            val initialId = sessionManager.getUserId()
            val backendAssignedId = backendClient.fetchOrRegisterBackendUserId(
                deviceId = initialId,
                name = name,
                phone = phone,
                batteryLevel = batteryPercentage.value,
                lat = lat,
                lon = lon
            )
            sessionManager.saveUserSession(name, phone, backendAssignedId, isAnonymous)
            _userProfile.value = sessionManager.getUserProfile(batteryPercentage.value)
            _isLoggedIn.value = true
            refreshAllBackendData()
        }
    }

    fun logout() {
        sessionManager.clearSession()
        _isLoggedIn.value = false
        _userProfile.value = sessionManager.getUserProfile(batteryPercentage.value)
    }

    fun getNearestTrustedResponderPhone(lat: Double, lon: Double): String {
        val localNumbers = sessionManager.getPrimaryTrustedSmsNumbers()
        if (localNumbers.isNotEmpty()) {
            return localNumbers.first()
        }
        return backendClient.getNearestTrustedResponderPhone(lat, lon)
    }

    // Mesh operations
    fun startPeerDiscovery() { nearbyManager.startAdvertisingAndDiscovery() }
    fun connectDevice(device: NearbyDevice) { nearbyManager.connectToDevice(device) }
    fun disconnect() { nearbyManager.disconnect() }
    fun rescan() { nearbyManager.resetAndRescan() }
    fun sendTextMessage(content: String) { nearbyManager.sendMessage(content.trim(), MessageType.TEXT) }
    fun triggerDirectSos(customText: String? = null) {
        val (lat, lon) = currentLocation.value
        nearbyManager.triggerEmergencySos(customText, lat, lon)
        refreshAllBackendData()
    }
    fun dismissSosTracking() { nearbyManager.dismissSosTracking() }
    fun toggleDiagnostics() { _showDiagnostics.value = !_showDiagnostics.value }
    fun dismissDiagnostics() { _showDiagnostics.value = false }
    fun openReportIncidentDialog() { _showReportIncidentDialog.value = true }
    fun dismissReportIncidentDialog() { _showReportIncidentDialog.value = false }
}
