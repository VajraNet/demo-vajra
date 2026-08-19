package com.vajranet.data.nearby

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.vajranet.data.local.SessionManager
import com.vajranet.data.model.ConnectionState
import com.vajranet.data.model.DeliveryStatus
import com.vajranet.data.model.MessageType
import com.vajranet.data.model.NearbyDevice
import com.vajranet.data.model.NearbyMessage
import com.vajranet.data.model.NearbyMessagePayload
import com.vajranet.data.model.SosStage
import com.vajranet.data.model.SosTrackingState
import com.vajranet.data.model.VictimNetworkStatus
import com.vajranet.data.system.BatteryMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random

data class ParsedPeerInfo(
    val userId: String,
    val displayName: String,
    val batteryPercentage: Int,
    val networkStatus: VictimNetworkStatus
)

class NearbyConnectionManager private constructor(
    private val context: Context,
    val networkMonitor: NetworkMonitor,
    val batteryMonitor: BatteryMonitor = BatteryMonitor(context.applicationContext)
) {

    companion object {
        private const val TAG = "VajraNearby"
        private const val SERVICE_ID = "com.vajranet.offline.SERVICE_ID"
        private const val BACKEND_URL = "https://vajranet-backoffice.onrender.com/api/v1/sos"
        private val STRATEGY = Strategy.P2P_CLUSTER

        @Volatile
        private var instance: NearbyConnectionManager? = null

        fun getInstance(context: Context): NearbyConnectionManager {
            return instance ?: synchronized(this) {
                instance ?: NearbyConnectionManager(
                    context.applicationContext,
                    NetworkMonitor(context.applicationContext)
                ).also { instance = it }
            }
        }

        fun parseEndpointName(rawName: String): ParsedPeerInfo {
            return try {
                if (rawName.contains("|")) {
                    val parts = rawName.split("|")
                    val userId = parts.getOrNull(0)?.trim() ?: rawName
                    val battery = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 100
                    val netStatus = try {
                        VictimNetworkStatus.valueOf(parts.getOrNull(2)?.trim() ?: "NO_CELLULAR_NO_INTERNET")
                    } catch (e: Exception) {
                        VictimNetworkStatus.NO_CELLULAR_NO_INTERNET
                    }
                    val dispName = parts.getOrNull(3)?.trim()?.ifBlank { null } ?: userId
                    ParsedPeerInfo(userId, dispName, battery, netStatus)
                } else {
                    ParsedPeerInfo(rawName, rawName, 100, VictimNetworkStatus.NO_CELLULAR_NO_INTERNET)
                }
            } catch (e: Exception) {
                ParsedPeerInfo(rawName, rawName, 100, VictimNetworkStatus.NO_CELLULAR_NO_INTERNET)
            }
        }
    }

    private val sessionManager = SessionManager(context.applicationContext)

    val localDeviceName: String
        get() = sessionManager.getUserId()

    fun getAdvertisingEndpointName(): String {
        val userId = sessionManager.getUserId()
        val battery = batteryMonitor.readCurrentBatteryPercentage()
        val netStatus = networkMonitor.victimNetworkStatus.value.name
        val name = sessionManager.getUserProfile().name.take(20)
        return "$userId|$battery|$netStatus|$name"
    }

    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(context.applicationContext)
    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow(ConnectionState.IDLE)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<NearbyDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<NearbyDevice>> = _discoveredDevices.asStateFlow()

    private val _connectedDevice = MutableStateFlow<NearbyDevice?>(null)
    val connectedDevice: StateFlow<NearbyDevice?> = _connectedDevice.asStateFlow()

    val connectedEndpoints: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val endpointNames = ConcurrentHashMap<String, String>()
    private val pendingConnections: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val lastAttemptTimes = ConcurrentHashMap<String, Long>()

    private val _messages = MutableStateFlow<List<NearbyMessage>>(emptyList())
    val messages: StateFlow<List<NearbyMessage>> = _messages.asStateFlow()

    private val _sentMessageCount = MutableStateFlow(0)
    val sentMessageCount: StateFlow<Int> = _sentMessageCount.asStateFlow()

    private val _receivedMessageCount = MutableStateFlow(0)
    val receivedMessageCount: StateFlow<Int> = _receivedMessageCount.asStateFlow()

    private val _totalBytesTransferred = MutableStateFlow(0L)
    val totalBytesTransferred: StateFlow<Long> = _totalBytesTransferred.asStateFlow()

    private val _sosTrackingState = MutableStateFlow(SosTrackingState())
    val sosTrackingState: StateFlow<SosTrackingState> = _sosTrackingState.asStateFlow()

    private val processedMessageIds = ConcurrentHashMap.newKeySet<String>()
    // Epidemic DTN packet buffer (Relays to newly connected peers and uploads on gateway encounter)
    private val bufferedPackets = CopyOnWriteArrayList<NearbyMessagePayload>()

    @Volatile
    private var isAdvertisingOrDiscovering = false

    private val jsonFormatter = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        // Continuous 4-Second DTN Sync & Gateway Flush Loop
        coroutineScope.launch {
            while (isActive) {
                try {
                    val isOnline = networkMonitor.isInternetAvailable.value
                    if (bufferedPackets.isNotEmpty()) {
                        if (isOnline) {
                            Log.i(TAG, "🌐 GATEWAY ACTIVE: Syncing ${bufferedPackets.size} buffered offline packets to Cloud Backend...")
                            val packetsToSync = bufferedPackets.toList()
                            for (packet in packetsToSync) {
                                if (packet.type == MessageType.SOS) {
                                    val success = postSosToBackendInternal(
                                        msgId = packet.id,
                                        message = packet.content,
                                        lat = packet.latitude ?: 12.9716,
                                        lon = packet.longitude ?: 77.5946,
                                        originDeviceId = packet.senderId
                                    )
                                    if (success) {
                                        bufferedPackets.remove(packet)
                                        broadcastGatewayAck(packet.id)
                                    }
                                }
                            }
                        } else if (connectedEndpoints.isNotEmpty()) {
                            // Relay buffered packets to all connected peers if not yet acknowledged
                            for (packet in bufferedPackets.toList()) {
                                val forwardPayload = packet.copy(hops = packet.hops + 1)
                                val jsonStr = jsonFormatter.encodeToString(forwardPayload)
                                val bytes = jsonStr.toByteArray(StandardCharsets.UTF_8)
                                val payload = Payload.fromBytes(bytes)
                                for (ep in connectedEndpoints) {
                                    try {
                                        connectionsClient.sendPayload(ep, payload)
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Sync loop payload send error: ${e.message}")
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Background sync loop error: ${e.message}")
                }
                delay(4000)
            }
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val rawName = info.endpointName
            val peerInfo = parseEndpointName(rawName)

            if (peerInfo.userId.equals(localDeviceName, ignoreCase = true) || rawName.contains(localDeviceName, ignoreCase = true)) {
                return
            }

            Log.d(TAG, "Discovered peer: $endpointId -> ${peerInfo.displayName} (Battery: ${peerInfo.batteryPercentage}%, Net: ${peerInfo.networkStatus})")
            endpointNames[endpointId] = peerInfo.displayName

            val isAlreadyConnected = connectedEndpoints.contains(endpointId)
            val newDevice = NearbyDevice(
                endpointId = endpointId,
                name = peerInfo.displayName,
                isConnecting = pendingConnections.contains(endpointId),
                isConnected = isAlreadyConnected,
                batteryPercentage = peerInfo.batteryPercentage,
                networkStatus = peerInfo.networkStatus
            )

            val currentList = _discoveredDevices.value.filterNot { it.endpointId == endpointId }
            _discoveredDevices.value = currentList + newDevice

            if (_connectionState.value == ConnectionState.SEARCHING || _connectionState.value == ConnectionState.DISCONNECTED || _connectionState.value == ConnectionState.IDLE) {
                _connectionState.value = if (isAlreadyConnected) ConnectionState.CONNECTED else ConnectionState.DEVICE_FOUND
            }

            // Automatic Handshake with Tie-Breaker to prevent connection collisions
            if (!isAlreadyConnected && !pendingConnections.contains(endpointId)) {
                val now = System.currentTimeMillis()
                val lastAttempt = lastAttemptTimes[endpointId]
                val canAttempt = (lastAttempt == null || (now - lastAttempt) > 2500)

                // Deterministic initiator: Device with smaller userId initiates; other waits to auto-accept
                val shouldInitiate = (localDeviceName < peerInfo.userId) || (lastAttempt != null && (now - lastAttempt) > 4000)

                if (canAttempt && shouldInitiate) {
                    try {
                        pendingConnections.add(endpointId)
                        lastAttemptTimes[endpointId] = now
                        _discoveredDevices.value = _discoveredDevices.value.map {
                            if (it.endpointId == endpointId) it.copy(isConnecting = true) else it
                        }
                        Log.i(TAG, "Initiating auto-connection to $endpointId (${peerInfo.displayName})...")
                        connectionsClient.requestConnection(getAdvertisingEndpointName(), endpointId, connectionLifecycleCallback)
                            .addOnFailureListener { e ->
                                pendingConnections.remove(endpointId)
                                _discoveredDevices.value = _discoveredDevices.value.map {
                                    if (it.endpointId == endpointId) it.copy(isConnecting = false) else it
                                }
                                Log.w(TAG, "Auto connection request note for $endpointId: ${e.message}")
                            }
                    } catch (e: Exception) {
                        pendingConnections.remove(endpointId)
                    }
                }
            }
        }

        override fun onEndpointLost(endpointId: String) {
            Log.d(TAG, "Lost endpoint: $endpointId")
            endpointNames.remove(endpointId)
            pendingConnections.remove(endpointId)
            _discoveredDevices.value = _discoveredDevices.value.filterNot { it.endpointId == endpointId }
            if (_discoveredDevices.value.isEmpty() && _connectionState.value == ConnectionState.DEVICE_FOUND) {
                _connectionState.value = ConnectionState.SEARCHING
            }
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val rawName = info.endpointName
            val peerInfo = parseEndpointName(rawName)
            endpointNames[endpointId] = peerInfo.displayName
            Log.i(TAG, "Connection initiated by peer: $endpointId (${peerInfo.displayName}). Auto-accepting immediately.")

            _connectionState.value = ConnectionState.CONNECTING
            _discoveredDevices.value = _discoveredDevices.value.map {
                if (it.endpointId == endpointId) it.copy(
                    isConnecting = true,
                    name = peerInfo.displayName,
                    batteryPercentage = peerInfo.batteryPercentage,
                    networkStatus = peerInfo.networkStatus
                ) else it
            }
            connectionsClient.acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener { e ->
                    Log.w(TAG, "Accept connection failed for $endpointId: ${e.message}")
                }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            pendingConnections.remove(endpointId)
            val statusCode = resolution.status.statusCode
            val isSuccess = statusCode == ConnectionsStatusCodes.STATUS_OK ||
                            statusCode == ConnectionsStatusCodes.STATUS_ALREADY_CONNECTED_TO_ENDPOINT

            val existing = _discoveredDevices.value.find { it.endpointId == endpointId }
            val peerName = endpointNames[endpointId] ?: existing?.name ?: "Node ${endpointId.takeLast(4)}"
            val peerBattery = existing?.batteryPercentage ?: 100
            val peerNet = existing?.networkStatus ?: VictimNetworkStatus.NO_CELLULAR_NO_INTERNET

            if (isSuccess) {
                connectedEndpoints.add(endpointId)
                val connected = NearbyDevice(
                    endpointId = endpointId,
                    name = peerName,
                    isConnecting = false,
                    isConnected = true,
                    batteryPercentage = peerBattery,
                    networkStatus = peerNet
                )
                _connectedDevice.value = connected
                _connectionState.value = ConnectionState.CONNECTED
                _discoveredDevices.value = _discoveredDevices.value.map {
                    if (it.endpointId == endpointId) it.copy(isConnecting = false, isConnected = true) else it
                }
                Log.i(TAG, "✅ Mesh connection established with $peerName ($endpointId). Total active links: ${connectedEndpoints.size}")

                // Send immediate handshake telemetry
                sendTelemetryHeartbeat(endpointId)

                // ⚡ EPIDEMIC DTN: Instantly flush all buffered SOS packets to this new peer node!
                if (bufferedPackets.isNotEmpty()) {
                    coroutineScope.launch {
                        for (packet in bufferedPackets) {
                            val forwardPayload = packet.copy(hops = packet.hops + 1)
                            sendPayloadToEndpoint(endpointId, forwardPayload)
                            Log.i(TAG, "⚡ Flushed buffered SOS packet ${packet.id} to new peer $peerName")
                        }
                    }
                }
            } else {
                Log.w(TAG, "Connection resolution failed for $endpointId: status $statusCode")
                connectedEndpoints.remove(endpointId)
                lastAttemptTimes[endpointId] = System.currentTimeMillis()
                _discoveredDevices.value = _discoveredDevices.value.map {
                    if (it.endpointId == endpointId) it.copy(isConnecting = false, isConnected = false) else it
                }
                if (connectedEndpoints.isEmpty()) {
                    _connectedDevice.value = null
                    _connectionState.value = if (_discoveredDevices.value.isNotEmpty()) ConnectionState.DEVICE_FOUND else ConnectionState.SEARCHING
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            Log.i(TAG, "Disconnected from $endpointId")
            connectedEndpoints.remove(endpointId)
            pendingConnections.remove(endpointId)
            endpointNames.remove(endpointId)
            lastAttemptTimes[endpointId] = System.currentTimeMillis()

            _discoveredDevices.value = _discoveredDevices.value.map {
                if (it.endpointId == endpointId) it.copy(isConnecting = false, isConnected = false) else it
            }

            if (connectedEndpoints.isEmpty()) {
                _connectedDevice.value = null
                _connectionState.value = if (_discoveredDevices.value.isNotEmpty()) ConnectionState.DEVICE_FOUND else ConnectionState.DISCONNECTED
            }
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES && payload.asBytes() != null) {
                val bytes = payload.asBytes()!!
                _totalBytesTransferred.value += bytes.size

                try {
                    val jsonStr = String(bytes, StandardCharsets.UTF_8)
                    val msgPayload = jsonFormatter.decodeFromString<NearbyMessagePayload>(jsonStr)

                    // Update sender device telemetry if present
                    if (msgPayload.senderBattery != null || msgPayload.senderNetworkStatus != null) {
                        val newBattery = msgPayload.senderBattery ?: 100
                        val newNet = try {
                            VictimNetworkStatus.valueOf(msgPayload.senderNetworkStatus ?: "NO_CELLULAR_NO_INTERNET")
                        } catch (e: Exception) {
                            VictimNetworkStatus.NO_CELLULAR_NO_INTERNET
                        }
                        _discoveredDevices.value = _discoveredDevices.value.map {
                            if (it.endpointId == endpointId) it.copy(batteryPercentage = newBattery, networkStatus = newNet) else it
                        }
                        if (_connectedDevice.value?.endpointId == endpointId) {
                            _connectedDevice.value = _connectedDevice.value?.copy(batteryPercentage = newBattery, networkStatus = newNet)
                        }
                    }

                    // 1. GATEWAY_ACK Handling (Multi-Hop Reverse Confirmation to Victim)
                    if (msgPayload.type == MessageType.GATEWAY_ACK) {
                        val activeSos = _sosTrackingState.value
                        bufferedPackets.removeAll { it.id == msgPayload.refId }

                        if (activeSos.messageId == msgPayload.refId || (activeSos.stage != SosStage.IDLE && activeSos.stage != SosStage.OFFICIALS_ACKNOWLEDGED)) {
                            _sosTrackingState.value = activeSos.copy(
                                stage = SosStage.OFFICIALS_ACKNOWLEDGED,
                                gatewayNodeName = msgPayload.senderName,
                                statusDetail = "✅ Delivered to Disaster Backend & Dashboard via Gateway ${msgPayload.senderName}!"
                            )
                            Log.i(TAG, "🎉 VICTIM SOS CONFIRMED DELIVERED BY GATEWAY: ${msgPayload.senderName}")
                        }

                        // Propagate GATEWAY_ACK across all mesh links to ensure original victim receives it
                        if (msgPayload.hops < msgPayload.maxHops) {
                            coroutineScope.launch {
                                forwardPacket(msgPayload, endpointId)
                            }
                        }
                        return
                    }

                    // 2. HEARTBEAT / TELEMETRY Handling
                    if (msgPayload.type == MessageType.HEARTBEAT) {
                        Log.d(TAG, "Received HEARTBEAT from ${msgPayload.senderName} (Battery: ${msgPayload.senderBattery}%)")
                        return
                    }

                    if (processedMessageIds.contains(msgPayload.id)) return
                    processedMessageIds.add(msgPayload.id)

                    // 3. Add to chat & local feed
                    val incomingMsg = NearbyMessage(
                        id = msgPayload.id,
                        senderId = msgPayload.senderId,
                        senderName = msgPayload.senderName,
                        type = msgPayload.type,
                        content = msgPayload.content,
                        timestamp = msgPayload.timestamp,
                        isMine = false,
                        status = DeliveryStatus.DELIVERED
                    )
                    _messages.value = _messages.value + incomingMsg
                    _receivedMessageCount.value += 1

                    // 4. AUTONOMOUS CLOUD GATEWAY RELAY & MULTI-HOP FORWARDING
                    if (msgPayload.type == MessageType.SOS) {
                        val isOnline = networkMonitor.isInternetAvailable.value
                        Log.i(TAG, "🚨 RECEIVED EMERGENCY SOS [${msgPayload.id}] from ${msgPayload.senderName} (Hops: ${msgPayload.hops}). Online Gateway Status: $isOnline")

                        if (isOnline) {
                            // This device is an active Gateway: Upload immediately to Cloud Backend!
                            Log.i(TAG, "⚡ GATEWAY INGESTION: Uploading relayed SOS [${msgPayload.id}] to Cloud Backend...")
                            coroutineScope.launch {
                                val success = postSosToBackendInternal(
                                    msgId = msgPayload.id,
                                    message = msgPayload.content,
                                    lat = msgPayload.latitude ?: 12.9716,
                                    lon = msgPayload.longitude ?: 77.5946,
                                    originDeviceId = msgPayload.senderId
                                )
                                if (success) {
                                    bufferedPackets.removeAll { it.id == msgPayload.id }
                                    // Send GATEWAY_ACK back through mesh to all connected nodes
                                    broadcastGatewayAck(msgPayload.id)
                                } else {
                                    // Keep in buffer for retry
                                    if (!bufferedPackets.any { it.id == msgPayload.id }) {
                                        bufferedPackets.add(msgPayload)
                                    }
                                }
                            }
                        } else {
                            // Device is offline: Buffer and forward to other connected peer nodes
                            if (!bufferedPackets.any { it.id == msgPayload.id }) {
                                bufferedPackets.add(msgPayload)
                            }

                            if (msgPayload.hops < msgPayload.maxHops) {
                                coroutineScope.launch {
                                    forwardPacket(msgPayload, endpointId)
                                }
                            }
                        }
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "Failed to parse incoming payload JSON", e)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    fun startAdvertisingAndDiscovery() {
        val advertisingName = getAdvertisingEndpointName()
        Log.i(TAG, "Ensuring advertising and discovery active as: $advertisingName")
        
        _connectionState.value = if (connectedEndpoints.isNotEmpty()) ConnectionState.CONNECTED else ConnectionState.SEARCHING

        val advOptions = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
        connectionsClient.startAdvertising(advertisingName, SERVICE_ID, connectionLifecycleCallback, advOptions)
            .addOnSuccessListener { 
                isAdvertisingOrDiscovering = true
                Log.d(TAG, "Advertising active.") 
            }
            .addOnFailureListener { e ->
                Log.d(TAG, "Advertising status note: ${e.message}")
            }

        val discOptions = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        connectionsClient.startDiscovery(SERVICE_ID, endpointDiscoveryCallback, discOptions)
            .addOnSuccessListener { 
                isAdvertisingOrDiscovering = true
                Log.d(TAG, "Discovery active.") 
            }
            .addOnFailureListener { e -> 
                Log.d(TAG, "Discovery status note: ${e.message}") 
            }
    }

    fun stopAdvertisingAndDiscovery() {
        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
            isAdvertisingOrDiscovering = false
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping advertising/discovery", e)
        }
    }

    fun connectToDevice(device: NearbyDevice) {
        val advertisingName = getAdvertisingEndpointName()
        pendingConnections.add(device.endpointId)
        lastAttemptTimes[device.endpointId] = System.currentTimeMillis()

        _connectionState.value = ConnectionState.CONNECTING
        _discoveredDevices.value = _discoveredDevices.value.map {
            if (it.endpointId == device.endpointId) it.copy(isConnecting = true) else it
        }

        Log.i(TAG, "Manual connection requested to ${device.endpointId} (${device.name})")
        connectionsClient.requestConnection(advertisingName, device.endpointId, connectionLifecycleCallback)
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to request connection to ${device.endpointId}", e)
                pendingConnections.remove(device.endpointId)
                _discoveredDevices.value = _discoveredDevices.value.map {
                    if (it.endpointId == device.endpointId) it.copy(isConnecting = false) else it
                }
                if (connectedEndpoints.isEmpty()) {
                    _connectionState.value = ConnectionState.DEVICE_FOUND
                }
            }
    }

    fun disconnect() {
        try {
            connectionsClient.stopAllEndpoints()
            connectedEndpoints.clear()
            endpointNames.clear()
            pendingConnections.clear()
            lastAttemptTimes.clear()
            _connectedDevice.value = null
            _connectionState.value = ConnectionState.DISCONNECTED
        } catch (e: Exception) {
            Log.e(TAG, "Error disconnecting", e)
        }
    }

    fun resetAndRescan() {
        disconnect()
        _discoveredDevices.value = emptyList()
        _messages.value = emptyList()
        startAdvertisingAndDiscovery()
    }

    private fun sendTelemetryHeartbeat(endpointId: String) {
        val payloadObj = NearbyMessagePayload(
            id = "HB-${UUID.randomUUID()}",
            senderId = localDeviceName,
            senderName = sessionManager.getUserProfile().name,
            type = MessageType.HEARTBEAT,
            content = "PING",
            timestamp = System.currentTimeMillis(),
            senderBattery = batteryMonitor.readCurrentBatteryPercentage(),
            senderNetworkStatus = networkMonitor.victimNetworkStatus.value.name
        )
        sendPayloadToEndpoint(endpointId, payloadObj)
    }

    fun sendMessage(content: String, type: MessageType = MessageType.TEXT) {
        val msgId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()

        val payloadObj = NearbyMessagePayload(
            id = msgId,
            senderId = localDeviceName,
            senderName = sessionManager.getUserProfile().name.ifBlank { localDeviceName },
            type = type,
            content = content,
            timestamp = timestamp,
            senderBattery = batteryMonitor.readCurrentBatteryPercentage(),
            senderNetworkStatus = networkMonitor.victimNetworkStatus.value.name
        )

        val localMsg = NearbyMessage(
            id = msgId,
            senderId = localDeviceName,
            senderName = sessionManager.getUserProfile().name.ifBlank { localDeviceName },
            type = type,
            content = content,
            timestamp = timestamp,
            isMine = true,
            status = DeliveryStatus.SENDING
        )
        _messages.value = _messages.value + localMsg

        broadcastPayload(payloadObj, msgId)
    }

    // -------------------------------------------------------------------------
    // Dual-Channel SOS Pipeline (Instant Mesh Broadcast + Cloud Dispatch)
    // -------------------------------------------------------------------------

    fun triggerEmergencySos(
        customMessage: String? = null,
        lat: Double = 12.9716,
        lon: Double = 77.5946
    ) {
        val validLat = if (lat != 0.0) lat else 12.9716
        val validLon = if (lon != 0.0) lon else 77.5946
        val msgId = "SOS-${System.currentTimeMillis()}-${Random.nextInt(100, 999)}"
        val sosText = customMessage ?: "EMERGENCY SOS: Citizen in distress! Immediate assistance required at ($validLat, $validLon)."
        val isOnline = networkMonitor.isInternetAvailable.value

        // Ensure active mesh discovery and advertising are running (without dropping existing links)
        startAdvertisingAndDiscovery()

        _sosTrackingState.value = SosTrackingState(
            stage = if (isOnline) SosStage.SENDING_DIRECT else SosStage.BROADCASTING_MESH,
            messageId = msgId,
            messageText = sosText,
            latitude = validLat,
            longitude = validLon,
            hopCount = 0,
            timestamp = System.currentTimeMillis(),
            statusDetail = if (isOnline) "Internet detected. Dispatching directly to Disaster Dashboard & broadcasting to mesh..." else "Broadcasting distress beacon across offline mesh peers..."
        )

        // 1. ALWAYS broadcast over mesh and buffer for store-carry-forward hopping
        broadcastSosOverMesh(msgId, sosText, validLat, validLon)

        // 2. Concurrently attempt Cloud Backend dispatch if internet is available
        coroutineScope.launch {
            if (isOnline) {
                val success = postSosToBackendInternal(msgId, sosText, validLat, validLon, localDeviceName)
                if (success) {
                    _sosTrackingState.value = _sosTrackingState.value.copy(
                        stage = SosStage.OFFICIALS_ACKNOWLEDGED,
                        statusDetail = "✅ Delivered directly to Disaster Backend & Dashboard!"
                    )
                    bufferedPackets.removeAll { it.id == msgId }
                    broadcastGatewayAck(msgId)
                } else {
                    _sosTrackingState.value = _sosTrackingState.value.copy(
                        stage = SosStage.BROADCASTING_MESH,
                        statusDetail = "Direct cloud dispatch pending. Multi-hop offline mesh active..."
                    )
                }
            }
        }
    }

    private fun broadcastSosOverMesh(msgId: String, text: String, lat: Double, lon: Double) {
        val payloadObj = NearbyMessagePayload(
            id = msgId,
            senderId = localDeviceName,
            senderName = sessionManager.getUserProfile().name.ifBlank { localDeviceName },
            type = MessageType.SOS,
            content = text,
            timestamp = System.currentTimeMillis(),
            hops = 0,
            maxHops = 5,
            latitude = lat,
            longitude = lon,
            senderBattery = batteryMonitor.readCurrentBatteryPercentage(),
            senderNetworkStatus = networkMonitor.victimNetworkStatus.value.name
        )

        if (!bufferedPackets.any { it.id == msgId }) {
            bufferedPackets.add(payloadObj)
        }

        val localMsg = NearbyMessage(
            id = msgId,
            senderId = localDeviceName,
            senderName = sessionManager.getUserProfile().name.ifBlank { localDeviceName },
            type = MessageType.SOS,
            content = text,
            timestamp = System.currentTimeMillis(),
            isMine = true,
            status = DeliveryStatus.SENDING
        )
        _messages.value = _messages.value + localMsg

        broadcastPayload(payloadObj, msgId)
    }

    private fun broadcastPayload(payloadObj: NearbyMessagePayload, msgId: String) {
        try {
            val jsonStr = jsonFormatter.encodeToString(payloadObj)
            val bytes = jsonStr.toByteArray(StandardCharsets.UTF_8)
            val payload = Payload.fromBytes(bytes)

            for (ep in connectedEndpoints) {
                connectionsClient.sendPayload(ep, payload)
            }
            _sentMessageCount.value += 1
            _totalBytesTransferred.value += bytes.size
            Log.i(TAG, "Broadcasted payload $msgId to ${connectedEndpoints.size} peers.")
        } catch (e: Exception) {
            Log.e(TAG, "Serialization/broadcast error", e)
        }
    }

    private fun sendPayloadToEndpoint(endpointId: String, payloadObj: NearbyMessagePayload) {
        try {
            val jsonStr = jsonFormatter.encodeToString(payloadObj)
            val bytes = jsonStr.toByteArray(StandardCharsets.UTF_8)
            connectionsClient.sendPayload(endpointId, Payload.fromBytes(bytes))
            Log.i(TAG, "Sent payload ${payloadObj.id} to $endpointId")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending payload to $endpointId: ${e.message}")
        }
    }

    private fun forwardPacket(incoming: NearbyMessagePayload, originEp: String) {
        val forwardPayload = incoming.copy(hops = incoming.hops + 1)
        try {
            val jsonStr = jsonFormatter.encodeToString(forwardPayload)
            val bytes = jsonStr.toByteArray(StandardCharsets.UTF_8)
            val payload = Payload.fromBytes(bytes)

            for (ep in connectedEndpoints) {
                if (ep != originEp) {
                    connectionsClient.sendPayload(ep, payload)
                    Log.i(TAG, "Forwarded packet ${incoming.id} to peer $ep (hop ${forwardPayload.hops})")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Forwarding error: ${e.message}")
        }
    }

    private fun broadcastGatewayAck(refMsgId: String) {
        val ackPayload = NearbyMessagePayload(
            id = "ACK-${System.currentTimeMillis()}-${Random.nextInt(100, 999)}",
            senderId = localDeviceName,
            senderName = sessionManager.getUserProfile().name.ifBlank { localDeviceName },
            type = MessageType.GATEWAY_ACK,
            content = "CONFIRMED_DELIVERED_TO_BACKEND",
            timestamp = System.currentTimeMillis(),
            refId = refMsgId,
            hops = 0,
            maxHops = 5,
            senderBattery = batteryMonitor.readCurrentBatteryPercentage(),
            senderNetworkStatus = networkMonitor.victimNetworkStatus.value.name
        )
        try {
            val jsonStr = jsonFormatter.encodeToString(ackPayload)
            val bytes = jsonStr.toByteArray(StandardCharsets.UTF_8)
            val payload = Payload.fromBytes(bytes)

            for (ep in connectedEndpoints) {
                connectionsClient.sendPayload(ep, payload)
            }
            Log.i(TAG, "Dispatched GATEWAY_ACK for SOS $refMsgId to all ${connectedEndpoints.size} peers.")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending GATEWAY_ACK: ${e.message}")
        }
    }

    private fun postSosToBackendInternal(
        msgId: String,
        message: String,
        lat: Double,
        lon: Double,
        originDeviceId: String
    ): Boolean {
        return try {
            val body = JSONObject().apply {
                put("message_id", msgId)
                put("message", message)
                put("severity", "CRITICAL")
                put("latitude", lat)
                put("longitude", lon)
                put("origin_device_id", originDeviceId)
            }

            val url = URL(BACKEND_URL)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; utf-8")
                setRequestProperty("Accept", "application/json")
                doOutput = true
                connectTimeout = 15000
                readTimeout = 15000
            }

            conn.outputStream.use { os: OutputStream ->
                val input = body.toString().toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }

            val code = conn.responseCode
            Log.i(TAG, "⚡ CLOUD SOS DISPATCH RESULT: HTTP $code for $msgId")
            code in 200..201
        } catch (e: Exception) {
            Log.e(TAG, "HTTP error posting SOS to backend: ${e.message}")
            false
        }
    }

    fun dismissSosTracking() {
        _sosTrackingState.value = SosTrackingState()
    }
}
