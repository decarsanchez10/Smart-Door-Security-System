package com.example.smartdoorsystem.data.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GroqAiService(
    private var apiKey: String = DEFAULT_API_KEY
) {
    companion object {
        const val DEFAULT_API_KEY = ""
        private val MODELS = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "mixtral-8x7b-32768",
            "deepseek-r1-distill-llama-70b",
            "qwen-2.5-32b"
        )
    }

    suspend fun queryAiAssistant(prompt: String, customApiKey: String? = null): String = withContext(Dispatchers.IO) {
        val activeKey = customApiKey?.trim()?.takeIf { it.isNotEmpty() } ?: apiKey.trim()

        if (activeKey.isNotEmpty()) {
            for (model in MODELS) {
                val result = executeQuery(prompt, activeKey, model)
                if (result.isSuccess) {
                    return@withContext result.getOrThrow()
                } else {
                    val err = result.exceptionOrNull()?.message ?: ""
                    // If 401 / Invalid API Key or network error, fallback to built-in answers immediately
                    if (err.contains("401") || err.contains("Invalid API Key") || err.contains("Unauthorized")) {
                        break
                    }
                }
            }
        }

        // Built-in intelligent answer fallback when API key is not working or unavailable
        return@withContext generateBuiltInAnswer(prompt)
    }

    fun generateBuiltInAnswer(prompt: String): String {
        val p = prompt.lowercase()
        return when {
            p.contains("fingerprint") || p.contains("enroll") || p.contains("scan") || p.contains("register") || p.contains("r307") || p.contains("biometric") -> {
                "• Physical Enrollment Required: Fingerprints can only be registered physically at the door sensor.\n" +
                "• Secure Storage: Biometric templates never leave the R307 sensor. The app only stores user names, roles, and sensor slot numbers.\n" +
                "• Instructions: At the door, press the Admin button -> Enter Admin PIN -> Select Enroll -> Follow LCD instructions."
            }
            p.contains("pin") || p.contains("password") || p.contains("code") || p.contains("wrong pin") -> {
                "• Admin PIN Access: The physical keypad at the door allows administrators to enroll new fingers or open the door.\n" +
                "• Wrong PIN Alert: If repeated incorrect PIN entries occur, the app will display a prominent Security Alert banner on your Dashboard."
            }
            p.contains("lock") || p.contains("unlock") || p.contains("door") || p.contains("status") || p.contains("state") -> {
                "• Door Security Status: The door status (Locked/Unlocked) updates in real-time via Firebase Realtime Database.\n" +
                "• Access Methods: Access is granted via valid R307 fingerprint scan or physical keypad PIN entry at the door."
            }
            p.contains("log") || p.contains("history") || p.contains("access") -> {
                "• Access Logs: Track every entry attempt with timestamp, user name, access method (Fingerprint or PIN), and status (Granted/Denied)."
            }
            p.contains("user") || p.contains("admin") || p.contains("delete") || p.contains("remove") -> {
                "• User Directory: Registered users are listed in Settings > Users.\n" +
                "• Deletion Policy: To remove a fingerprint or user, use Administrator mode at the physical door keypad."
            }
            else -> {
                "Smart Door System Assistant (Built-in Mode):\n" +
                "• Fingerprints are physically enrolled at the door sensor (R307).\n" +
                "• Door status & access logs update in real time.\n" +
                "• You can ask about 'fingerprint enrollment', 'door status', 'pin alerts', or 'access logs'."
            }
        }
    }

    private fun executeQuery(prompt: String, key: String, model: String): Result<String> {
        return try {
            val url = URL("https://api.groq.com/openai/v1/chat/completions")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.doOutput = true
            connection.connectTimeout = 12000
            connection.readTimeout = 12000

            val payload = JSONObject().apply {
                put("model", model)
                val messages = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", "You are the Smart Door System AI Security Assistant. Answer questions about smart home security and door status concisely. Note: You never see or process raw fingerprint biometric data.")
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    })
                }
                put("messages", messages)
                put("max_tokens", 300)
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val responseText = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        sb.append(line)
                    }
                    sb.toString()
                }
                val json = JSONObject(responseText)
                val choices = json.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    val firstChoice = choices.getJSONObject(0)
                    val messageObj = firstChoice.getJSONObject("message")
                    val content = messageObj.optString("content", "").trim()
                    if (content.isNotEmpty()) {
                        return Result.success(content)
                    }
                }
                Result.failure(Exception("AI returned an empty response."))
            } else {
                val errorStream = connection.errorStream ?: connection.inputStream
                val errorText = BufferedReader(InputStreamReader(errorStream, Charsets.UTF_8)).use { it.readText() }
                val parsedError = parseErrorMessage(errorText, responseCode)
                Result.failure(Exception(parsedError))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseErrorMessage(rawErrorText: String, responseCode: Int): String {
        return try {
            val json = JSONObject(rawErrorText)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optString("message") ?: json.optString("message")
            if (!msg.isNullOrBlank()) {
                "Groq API Error ($responseCode): $msg"
            } else {
                "Groq API Error ($responseCode): $rawErrorText"
            }
        } catch (_: Exception) {
            "Groq API Error ($responseCode): $rawErrorText"
        }
    }
}
