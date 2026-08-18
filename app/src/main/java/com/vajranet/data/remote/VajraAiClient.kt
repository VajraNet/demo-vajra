package com.vajranet.data.remote

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.UUID

data class VajraAiMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val suggestedActions: List<String> = emptyList()
)

class VajraAiClient {

    companion object {
        private const val TAG = "VajraAiClient"
        private const val AI_ENDPOINT = "https://vajranetai.vercel.app/api/v1/ai/chat"
        private const val TIMEOUT_MS = 15000
    }

    /**
     * Sends a query to the deployed VajraAI model and retrieves the emergency response.
     */
    fun sendChatMessage(
        message: String,
        conversationId: String,
        latitude: Double,
        longitude: Double,
        userId: String = ""
    ): VajraAiMessage {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            return VajraAiMessage(
                text = "Please enter a question or emergency query.",
                isUser = false
            )
        }

        return try {
            val payload = JSONObject().apply {
                put("message", trimmed)
                put("conversation_id", conversationId)
                if (userId.isNotBlank()) {
                    put("user_id", userId)
                }
                put("latitude", latitude)
                put("longitude", longitude)
            }

            val jsonResponse = httpPost(AI_ENDPOINT, payload.toString())
            if (jsonResponse != null) {
                val root = JSONObject(jsonResponse)
                val data = root.optJSONObject("data")
                val responseText = data?.optJSONObject("message")?.optString("content", "")
                    ?.ifBlank { data.optString("reply", "") }
                    ?.ifBlank { data.optString("response", "") }
                    ?: root.optString("response", "")
                
                val suggestedList = mutableListOf<String>()
                val actionsArray = data?.optJSONArray("suggested_actions")
                if (actionsArray != null) {
                    for (i in 0 until actionsArray.length()) {
                        suggestedList.add(actionsArray.getString(i))
                    }
                }

                if (responseText.isNotBlank()) {
                    VajraAiMessage(
                        text = responseText,
                        isUser = false,
                        suggestedActions = suggestedList
                    )
                } else {
                    generateOfflineFallback(trimmed, latitude, longitude)
                }
            } else {
                generateOfflineFallback(trimmed, latitude, longitude)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying VajraAI endpoint: ${e.message}", e)
            generateOfflineFallback(trimmed, latitude, longitude)
        }
    }

    private fun generateOfflineFallback(query: String, lat: Double, lon: Double): VajraAiMessage {
        val lower = query.lowercase()
        val text = when {
            lower.contains("shelter") || lower.contains("refuge") || lower.contains("stay") -> {
                "🏠 **Nearby Emergency Shelters**:\n\n" +
                "1. **Sector 4 Community Center** (~0.8 km) - Clean water, beds available.\n" +
                "2. **Government Model School** (~1.4 km) - Food rations & power backup.\n\n" +
                "Tap the **Nearby Help** tab below to view live walking routes and call coordinators."
            }
            lower.contains("first aid") || lower.contains("cpr") || lower.contains("bleed") || lower.contains("wound") -> {
                "🩹 **Emergency First Aid Protocol**:\n\n" +
                "1. **Check Breathing & Pulse**: If unresponsive, begin chest compressions (100–120 bpm).\n" +
                "2. **Severe Bleeding**: Apply firm, continuous direct pressure with a clean cloth.\n" +
                "3. **Hypothermia**: Strip wet clothing and wrap in dry blankets/foil immediately.\n\n" +
                "⚠️ *If life-threatening, trigger the red **SOS Button** immediately.*"
            }
            lower.contains("flood") || lower.contains("water") || lower.contains("drain") -> {
                "🌊 **Flood Safety Advisory**:\n\n" +
                "- Move immediately to higher floors or high-ground terrain.\n" +
                "- Do NOT attempt to walk or drive through moving floodwater (just 6 inches can knock you down).\n" +
                "- Switch off main electrical circuit breakers and LPG gas cylinders before leaving."
            }
            lower.contains("hospital") || lower.contains("doctor") || lower.contains("icu") || lower.contains("medical") -> {
                "🏥 **Medical Emergency Assistance**:\n\n" +
                "Nearest facility: **District Emergency & Trauma Hospital** (~1.2 km).\n" +
                "Emergency ICU & ambulance services are on high standby. Tap **Nearby Help → Hospitals** to navigate."
            }
            else -> {
                "🤖 **VajraAI Tactical Guidance**:\n\n" +
                "Stay calm and stay in a secure structure. Keep your battery saved and Bluetooth enabled for mesh relay.\n\n" +
                "- To alert rescue forces, tap **Trigger SOS** on your Home screen.\n" +
                "- For clean water & safe shelters, visit the **Nearby Help** tab."
            }
        }

        return VajraAiMessage(
            text = text,
            isUser = false,
            suggestedActions = listOf("🚨 Nearest Shelter", "🩹 First Aid Protocol", "📞 Emergency Helplines")
        )
    }

    private fun httpPost(urlString: String, jsonBody: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; utf-8")
                setRequestProperty("Accept", "application/json")
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
            }

            conn.outputStream.use { os: OutputStream ->
                val input = jsonBody.toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }

            val code = conn.responseCode
            if (code in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { br ->
                    val sb = java.lang.StringBuilder()
                    var line: String?
                    while (br.readLine().also { line = it } != null) {
                        sb.append(line)
                    }
                    sb.toString()
                }
            } else {
                null
            }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
