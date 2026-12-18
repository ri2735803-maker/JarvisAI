package com.jarvis.ai.data.remote

import com.jarvis.ai.data.local.JarvisPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class GeminiBrainRepository(private val prefs: JarvisPreferences) {

    companion object {
        private const val BASE_URL = "https://googleapis.com"
    }

    suspend fun askJarvis(userPrompt: String): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = prefs.getApiKey().trim()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Invalid API Key: API Key is empty. Please enter a valid Gemini API Key.")
            )
        }

        val selectedModel = prefs.getModelName().trim().ifEmpty { "gemini-2.5-flash" }
        val endpointUrl = "$BASE_URL/$selectedModel:generateContent"

        try {
            val url = URL(endpointUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
                connectTimeout = 20000
                readTimeout = 25000
                doOutput = true
            }

            val systemPrompt = "You are J.A.R.V.I.S., an advanced personal AI assistant on Android. Address the user respectfully as Sir. Keep answers concise, accurate, and natural. Reply in the same language the user uses (Bangla, English, or Banglish)."

            val requestJson = JSONObject().apply {
                put("system_instruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemPrompt))
                    })
                })
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", userPrompt))
                        })
                    })
                })
            }

            OutputStreamWriter(connection.outputStream, "UTF-8").use { writer ->
                writer.write(requestJson.toString())
                writer.flush()
            }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
            val responseText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
            } else {
                ""
            }

            if (responseCode in 200..299) {
                val jsonResponse = JSONObject(responseText)
                val reply = jsonResponse.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()

                if (!reply.isNullOrEmpty()) {
                    Result.success(reply)
                } else {
                    Result.failure(Exception("API Response Error: Received empty content from $selectedModel."))
                }
            } else {
                val serverDetail = extractSafeErrorMessage(responseText, apiKey)
                val formattedError = when (responseCode) {
                    400 -> "Invalid Request / Invalid API Key (HTTP 400): $serverDetail"
                    401 -> "Unauthorized / Invalid API Key (HTTP 401): $serverDetail"
                    403 -> "Access Denied / Invalid API Key (HTTP 403): $serverDetail"
                    404 -> "Model Not Found (HTTP 404): '$selectedModel' is unavailable. $serverDetail"
                    429 -> "Quota Exceeded / Rate Limit (HTTP 429): Too many requests. $serverDetail"
                    in 500..599 -> "Gemini Server Error (HTTP $responseCode): Google AI service temporarily unavailable."
                    else -> "API Error (HTTP $responseCode): $serverDetail"
                }
                Result.failure(Exception(formattedError))
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(Exception("Network Timeout: Connection to Gemini server timed out. Please check your internet speed."))
        } catch (e: UnknownHostException) {
            Result.failure(Exception("Network Error: No internet connection or DNS lookup failed."))
        } catch (e: Exception) {
            val safeMsg = (e.localizedMessage ?: "Unexpected network failure").replace(apiKey, "[REDACTED]")
            Result.failure(Exception("Network Error: $safeMsg"))
        }
    }

    private fun extractSafeErrorMessage(rawBody: String, apiKey: String): String {
        return try {
            val msg = JSONObject(rawBody).optJSONObject("error")?.optString("message") ?: "Check API configuration."
            msg.replace(apiKey, "[REDACTED]")
        } catch (e: Exception) {
            "Unable to parse server error details."
        }
    }
}
