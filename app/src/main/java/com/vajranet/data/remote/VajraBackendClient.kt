package com.vajranet.data.remote

import android.util.Log
import com.vajranet.data.model.Announcement
import com.vajranet.data.model.Hospital
import com.vajranet.data.model.IncidentReport
import com.vajranet.data.model.ReliefCenter
import com.vajranet.data.model.Shelter
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class VajraBackendClient {

    companion object {
        private const val TAG = "VajraBackendClient"
        private const val BASE_URL = "https://vajranet-backoffice.onrender.com/api/v1"
    }

    /**
     * Registers the citizen's device on the backend database and verifies the canonical Vajra ID.
     */
    fun fetchOrRegisterBackendUserId(
        deviceId: String,
        name: String,
        phone: String,
        batteryLevel: Int = 85,
        lat: Double = 12.9716,
        lon: Double = 77.5946
    ): String {
        return try {
            val payload = JSONObject().apply {
                put("device_id", deviceId)
                put("device_type", "USER_PHONE")
                put("battery_level", batteryLevel)
                put("mesh_hop_count", 0)
                put("latitude", lat)
                put("longitude", lon)
            }
            val response = httpPostWithResponse("$BASE_URL/devices/register", payload.toString())
            if (response != null) {
                val obj = JSONObject(response)
                val data = obj.optJSONObject("data")
                if (data != null) {
                    val assignedDeviceId = data.optString("device_id", "")
                    if (assignedDeviceId.isNotBlank()) return assignedDeviceId
                    val assignedId = data.optString("id", "")
                    if (assignedId.isNotBlank()) return assignedId
                }
            }
            deviceId
        } catch (e: Exception) {
            Log.w(TAG, "Device registration offline fallback: ${e.message}")
            deviceId
        }
    }

    /**
     * Searches for registered trusted responder / gateway devices on the backend and returns
     * the phone number of the nearest trusted device to the user's GPS coordinates.
     */
    fun getNearestTrustedResponderPhone(userLat: Double, userLon: Double): String {
        return try {
            val endpoint = "$BASE_URL/devices/nearby?lat=$userLat&lng=$userLon&radius_km=150.0"
            var json = httpGet(endpoint) ?: httpGet("$BASE_URL/devices/trusted/") ?: httpGet("$BASE_URL/devices")
            if (json != null) {
                val dataObj = JSONObject(json).optJSONArray("data")
                if (dataObj != null && dataObj.length() > 0) {
                    var minDistance = Double.MAX_VALUE
                    var nearestPhone: String? = null

                    for (i in 0 until dataObj.length()) {
                        val dev = dataObj.getJSONObject(i)
                        val devLat = dev.optDouble("latitude", Double.NaN)
                        val devLon = dev.optDouble("longitude", Double.NaN)
                        val phone = dev.optString("contact_phone", "").ifBlank {
                            dev.optString("phone", "")
                        }

                        if (phone.isNotBlank()) {
                            if (!devLat.isNaN() && !devLon.isNaN()) {
                                val dist = calculateDistanceKm(userLat, userLon, devLat, devLon)
                                if (dist < minDistance) {
                                    minDistance = dist
                                    nearestPhone = phone
                                }
                            } else if (nearestPhone == null) {
                                nearestPhone = phone
                            }
                        }
                    }
                    if (nearestPhone != null) return nearestPhone
                }
            }
            "+91 98765 43210"
        } catch (e: Exception) {
            Log.w(TAG, "Error finding nearest trusted responder device: ${e.message}")
            "+91 98765 43210"
        }
    }

    /**
     * Fetches real shelters from the backend database.
     * Tries nearby radius first; if empty, fetches all registered shelters from the database and sorts by distance.
     */
    fun getShelters(lat: Double, lon: Double, radiusKm: Double = 50.0): List<Shelter> {
        return try {
            val endpoint = "$BASE_URL/shelters/nearby?latitude=$lat&longitude=$lon&radius_km=$radiusKm"
            var json = httpGet(endpoint)
            var list = if (json != null) parseShelters(json, lat, lon) else emptyList()

            // If empty in immediate radius, fetch all database shelters so user always has safety evacuation info
            if (list.isEmpty()) {
                json = httpGet("$BASE_URL/shelters") ?: httpGet("$BASE_URL/resources/shelters?latitude=$lat&longitude=$lon")
                if (json != null) {
                    list = parseShelters(json, lat, lon)
                }
            }
            list
        } catch (e: Exception) {
            Log.w(TAG, "Error fetching shelters: ${e.message}")
            emptyList()
        }
    }

    /**
     * Fetches real hospitals from the backend database.
     * Tries nearby radius first; if empty, fetches all registered hospitals from the database and sorts by distance.
     */
    fun getHospitals(lat: Double, lon: Double, radiusKm: Double = 50.0): List<Hospital> {
        return try {
            val endpoint = "$BASE_URL/hospitals/nearby?latitude=$lat&longitude=$lon&radius_km=$radiusKm"
            var json = httpGet(endpoint)
            var list = if (json != null) parseHospitals(json, lat, lon) else emptyList()

            if (list.isEmpty()) {
                json = httpGet("$BASE_URL/hospitals") ?: httpGet("$BASE_URL/resources/hospitals?latitude=$lat&longitude=$lon")
                if (json != null) {
                    list = parseHospitals(json, lat, lon)
                }
            }
            list
        } catch (e: Exception) {
            Log.w(TAG, "Error fetching hospitals: ${e.message}")
            emptyList()
        }
    }

    /**
     * Fetches real relief centers from the backend database.
     * Tries nearby radius first; if empty, fetches all registered relief centers from the database and sorts by distance.
     */
    fun getReliefCenters(lat: Double, lon: Double, radiusKm: Double = 50.0): List<ReliefCenter> {
        return try {
            val endpoint = "$BASE_URL/relief-centers/nearby?latitude=$lat&longitude=$lon&radius_km=$radiusKm"
            var json = httpGet(endpoint)
            var list = if (json != null) parseReliefCenters(json, lat, lon) else emptyList()

            if (list.isEmpty()) {
                json = httpGet("$BASE_URL/relief-centers") ?: httpGet("$BASE_URL/resources/relief-centers?latitude=$lat&longitude=$lon")
                if (json != null) {
                    list = parseReliefCenters(json, lat, lon)
                }
            }
            list
        } catch (e: Exception) {
            Log.w(TAG, "Error fetching relief centers: ${e.message}")
            emptyList()
        }
    }

    /**
     * Fetches real active SOS alerts from the backend database.
     */
    fun getActiveSosList(): List<JSONObject> {
        return try {
            val json = httpGet("$BASE_URL/sos")
            if (json != null) {
                val list = mutableListOf<JSONObject>()
                val root = JSONObject(json)
                val arr = root.optJSONArray("data") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    list.add(arr.getJSONObject(i))
                }
                list
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error fetching active SOS from backend: ${e.message}")
            emptyList()
        }
    }

    /**
     * Fetches real incident reports from the backend database.
     */
    fun getIncidents(): List<IncidentReport> {
        return try {
            val json = httpGet("$BASE_URL/incidents")
            if (json != null) {
                parseIncidents(json)
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error fetching incidents: ${e.message}")
            emptyList()
        }
    }

    fun reportIncident(
        title: String,
        description: String,
        type: String,
        lat: Double,
        lon: Double,
        severity: String,
        mediaUrls: List<String> = emptyList()
    ): Boolean {
        return try {
            val payload = JSONObject().apply {
                put("title", title)
                put("description", description)
                put("type", type)
                put("latitude", lat)
                put("longitude", lon)
                put("severity", severity)
                put("media_urls", JSONArray(mediaUrls))
            }
            val code = httpPost("$BASE_URL/incidents", payload.toString())
            code in 200..201
        } catch (e: Exception) {
            Log.e(TAG, "Error reporting incident: ${e.message}")
            false
        }
    }

    /**
     * Fetches real announcements from the backend database.
     */
    fun getAnnouncements(): List<Announcement> {
        return try {
            val json = httpGet("$BASE_URL/announcements")
            if (json != null) {
                parseAnnouncements(json)
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error fetching announcements: ${e.message}")
            emptyList()
        }
    }

    // -------------------------------------------------------------------------
    // Distance calculation (Haversine formula)
    // -------------------------------------------------------------------------
    private fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0 // Earth radius in KM
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    // -------------------------------------------------------------------------
    // HTTP Helpers
    // -------------------------------------------------------------------------

    private fun httpGet(urlStr: String): String? {
        return try {
            val url = URL(urlStr)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VajraNet/2.0 (Android; Emergency-App)")
                connectTimeout = 6000
                readTimeout = 6000
            }
            if (conn.responseCode in 200..299) {
                val reader = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8))
                val sb = StringBuilder()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    sb.append(line)
                }
                reader.close()
                sb.toString()
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun httpPost(urlStr: String, jsonBody: String): Int {
        return try {
            val url = URL(urlStr)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VajraNet/2.0 (Android; Emergency-App)")
                doOutput = true
                connectTimeout = 6000
                readTimeout = 6000
            }
            conn.outputStream.use { os: OutputStream ->
                val input = jsonBody.toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }
            conn.responseCode
        } catch (e: Exception) {
            -1
        }
    }

    private fun httpPostWithResponse(urlStr: String, jsonBody: String): String? {
        return try {
            val url = URL(urlStr)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VajraNet/2.0 (Android; Emergency-App)")
                doOutput = true
                connectTimeout = 6000
                readTimeout = 6000
            }
            conn.outputStream.use { os: OutputStream ->
                val input = jsonBody.toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }
            if (conn.responseCode in 200..299) {
                val reader = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8))
                val sb = StringBuilder()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    sb.append(line)
                }
                reader.close()
                sb.toString()
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    // -------------------------------------------------------------------------
    // JSON Parsers (Strict Database Unpacking)
    // -------------------------------------------------------------------------

    private fun parseShelters(jsonStr: String, userLat: Double, userLon: Double): List<Shelter> {
        val list = mutableListOf<Shelter>()
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("data") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val cap = obj.optInt("capacity", 0)
            val occ = obj.optInt("occupied", 0)
            val sLat = obj.optDouble("latitude", userLat)
            val sLon = obj.optDouble("longitude", userLon)
            val dist = if (obj.has("distance_km") && !obj.isNull("distance_km")) {
                obj.optDouble("distance_km")
            } else {
                calculateDistanceKm(userLat, userLon, sLat, sLon)
            }

            list.add(
                Shelter(
                    id = obj.optString("id", "SHELTER-$i"),
                    name = obj.optString("name", "Emergency Evacuation Shelter"),
                    description = obj.optString("description", "Registered disaster relief shelter"),
                    latitude = sLat,
                    longitude = sLon,
                    address = obj.optString("address", "Relief Sector"),
                    capacity = cap,
                    occupied = occ,
                    availableCapacity = obj.optInt("available_capacity", maxOf(0, cap - occ)),
                    status = obj.optString("status", "ACTIVE"),
                    distanceKm = Math.round(dist * 10.0) / 10.0,
                    contactPhone = obj.optString("contact_phone", "+91 98765 43210")
                )
            )
        }
        return list.sortedBy { it.distanceKm ?: 0.0 }
    }

    private fun parseHospitals(jsonStr: String, userLat: Double, userLon: Double): List<Hospital> {
        val list = mutableListOf<Hospital>()
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("data") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val hLat = obj.optDouble("latitude", userLat)
            val hLon = obj.optDouble("longitude", userLon)
            val dist = if (obj.has("distance_km") && !obj.isNull("distance_km")) {
                obj.optDouble("distance_km")
            } else {
                calculateDistanceKm(userLat, userLon, hLat, hLon)
            }

            list.add(
                Hospital(
                    id = obj.optString("id", "HOSPITAL-$i"),
                    name = obj.optString("name", "Emergency Hospital & Trauma Centre"),
                    latitude = hLat,
                    longitude = hLon,
                    address = obj.optString("address", "Medical Wing"),
                    phone = obj.optString("phone", "+91 80 2297 5000"),
                    totalBeds = obj.optInt("total_beds", 0),
                    icuBeds = obj.optInt("icu_beds", 0),
                    availableIcu = obj.optInt("available_icu", obj.optInt("available_beds", 0)),
                    oxygenAvailable = obj.optBoolean("oxygen_available", true),
                    status = obj.optString("status", "OPERATIONAL"),
                    distanceKm = Math.round(dist * 10.0) / 10.0
                )
            )
        }
        return list.sortedBy { it.distanceKm ?: 0.0 }
    }

    private fun parseReliefCenters(jsonStr: String, userLat: Double, userLon: Double): List<ReliefCenter> {
        val list = mutableListOf<ReliefCenter>()
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("data") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val rLat = obj.optDouble("latitude", userLat)
            val rLon = obj.optDouble("longitude", userLon)
            val dist = if (obj.has("distance_km") && !obj.isNull("distance_km")) {
                obj.optDouble("distance_km")
            } else {
                calculateDistanceKm(userLat, userLon, rLat, rLon)
            }

            list.add(
                ReliefCenter(
                    id = obj.optString("id", "RELIEF-$i"),
                    name = obj.optString("name", "Disaster Relief Supply Depot"),
                    latitude = rLat,
                    longitude = rLon,
                    address = obj.optString("address", "Community Relief Post"),
                    suppliesSummary = obj.optString("supplies_summary", "Ration kits, filtered water tanks, emergency power"),
                    status = obj.optString("status", "OPEN"),
                    contactPhone = obj.optString("contact_phone", "+91 94444 33220"),
                    distanceKm = Math.round(dist * 10.0) / 10.0
                )
            )
        }
        return list.sortedBy { it.distanceKm ?: 0.0 }
    }

    private fun parseIncidents(jsonStr: String): List<IncidentReport> {
        val list = mutableListOf<IncidentReport>()
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("data") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val mediaArr = obj.optJSONArray("media_urls") ?: JSONArray()
            val mediaList = mutableListOf<String>()
            for (m in 0 until mediaArr.length()) {
                mediaList.add(mediaArr.getString(m))
            }
            list.add(
                IncidentReport(
                    id = obj.optString("id", "INC-$i"),
                    title = obj.optString("title", "Hazard Reported"),
                    description = obj.optString("description", ""),
                    type = obj.optString("type", "FLOOD"),
                    latitude = obj.optDouble("latitude", 0.0),
                    longitude = obj.optDouble("longitude", 0.0),
                    severity = obj.optString("severity", "HIGH"),
                    status = obj.optString("status", "REPORTED"),
                    mediaUrls = mediaList,
                    createdAt = obj.optString("created_at", "Recently")
                )
            )
        }
        return list
    }

    private fun parseAnnouncements(jsonStr: String): List<Announcement> {
        val list = mutableListOf<Announcement>()
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("data") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                Announcement(
                    id = obj.optString("id", "ANN-$i"),
                    title = obj.optString("title", "Emergency Broadcast"),
                    content = obj.optString("content", ""),
                    priority = obj.optString("priority", "HIGH"),
                    author = obj.optString("author", "NDRF Command Centre"),
                    createdAt = obj.optString("created_at", "Recently")
                )
            )
        }
        return list
    }
}
