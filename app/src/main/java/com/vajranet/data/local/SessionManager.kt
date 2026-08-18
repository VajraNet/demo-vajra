package com.vajranet.data.local

import android.content.Context
import android.content.SharedPreferences
import com.vajranet.data.model.EmergencyContact
import com.vajranet.data.model.UserProfile
import com.vajranet.utils.VajraIdGenerator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SessionManager(context: Context) {

    companion object {
        private const val PREF_NAME = "vajranet_session_prefs"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USER_ID = "vajranet_unique_id"
        private const val KEY_NAME = "user_name"
        private const val KEY_PHONE = "user_phone"
        private const val KEY_IS_ANONYMOUS = "is_anonymous"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_OFFLINE_MAP_DOWNLOADED = "offline_map_downloaded"
        private const val KEY_IS_DARK_MODE = "is_dark_mode"
        private const val KEY_TRUSTED_CONTACTS_JSON = "trusted_contacts_json"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private val json = Json { ignoreUnknownKeys = true }

    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_IS_LOGGED_IN, false)

    /**
     * Dark/Light mode theme state (Light mode is default)
     */
    fun isDarkMode(): Boolean = prefs.getBoolean(KEY_IS_DARK_MODE, false)

    fun setDarkMode(isDark: Boolean) {
        prefs.edit().putBoolean(KEY_IS_DARK_MODE, isDark).apply()
    }

    /**
     * Retrieves or generates the permanent canonical VajraNet User ID.
     */
    fun getUserId(): String {
        var id = prefs.getString(KEY_USER_ID, null)
        if (id == null || !VajraIdGenerator.isValidVajraId(id)) {
            id = VajraIdGenerator.generateVajraId()
            prefs.edit().putString(KEY_USER_ID, id).apply()
        }
        return id
    }

    fun setUserId(backendUserId: String) {
        if (backendUserId.isNotBlank()) {
            prefs.edit().putString(KEY_USER_ID, backendUserId).apply()
        }
    }

    fun saveUserSession(name: String, phone: String, userId: String? = null, isAnonymous: Boolean = false) {
        val finalUserId = if (userId != null && VajraIdGenerator.isValidVajraId(userId)) userId else getUserId()
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_USER_ID, finalUserId)
            .putString(KEY_NAME, name)
            .putString(KEY_PHONE, phone)
            .putBoolean(KEY_IS_ANONYMOUS, isAnonymous)
            .apply()
    }

    fun getUserProfile(batteryLevel: Int = 85): UserProfile {
        val uid = getUserId()
        return UserProfile(
            userId = uid,
            name = prefs.getString(KEY_NAME, if (isAnonymous()) "Citizen Guest" else "Disaster Responder") ?: "Citizen Guest",
            phone = prefs.getString(KEY_PHONE, if (isAnonymous()) "9876543210" else "9876543210") ?: "9876543210",
            role = "CITIZEN",
            isAnonymous = isAnonymous(),
            deviceNodeId = uid,
            batteryPercentage = batteryLevel
        )
    }

    fun isAnonymous(): Boolean = prefs.getBoolean(KEY_IS_ANONYMOUS, false)

    fun isOfflineMapDownloaded(): Boolean = prefs.getBoolean(KEY_OFFLINE_MAP_DOWNLOADED, false)

    fun setOfflineMapDownloaded(downloaded: Boolean) {
        prefs.edit().putBoolean(KEY_OFFLINE_MAP_DOWNLOADED, downloaded).apply()
    }

    /**
     * Local storage for trusted contacts & emergency numbers
     */
    fun saveEmergencyContacts(contacts: List<EmergencyContact>) {
        try {
            val jsonStr = json.encodeToString(contacts)
            prefs.edit().putString(KEY_TRUSTED_CONTACTS_JSON, jsonStr).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getEmergencyContacts(): List<EmergencyContact> {
        val raw = prefs.getString(KEY_TRUSTED_CONTACTS_JSON, null)
        if (!raw.isNullOrBlank()) {
            try {
                return json.decodeFromString<List<EmergencyContact>>(raw)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        val defaultContacts = listOf(
            EmergencyContact("EC-1", "National Emergency Helpline", "112", "Central Command"),
            EmergencyContact("EC-2", "NDRF Disaster Rescue Helpline", "1078", "Disaster Rescue"),
            EmergencyContact("EC-3", "State Disaster Control Room", "1070", "Relief Ops"),
            EmergencyContact("EC-4", "Emergency Ambulance", "102", "Medical Wing")
        )
        saveEmergencyContacts(defaultContacts)
        return defaultContacts
    }

    fun getPrimaryTrustedSmsNumbers(): List<String> {
        val list = getEmergencyContacts()
        val numbers = list.map { it.phone.trim() }.filter { it.isNotBlank() }
        return if (numbers.isNotEmpty()) numbers else listOf("112", "1078", "1070")
    }

    fun clearSession() {
        prefs.edit().clear().apply()
    }
}
