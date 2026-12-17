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
import java.net.URL

class GeminiBrainRepository(private val prefs: JarvisPreferences) {

    suspend fun askJarvis(userPrompt: String): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = prefs.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("API Key missing. Open Drawer -> API Configuration to add your Gemini API Key.")
            )
        }

        val model = prefs.getModelName()
        val endpoint = "https://googleapis.com"

        try {
            val url = URL(endpoint)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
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
            val responseText = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }

            if (responseCode in 200..299) {
                val jsonResponse = JSONObject(responseText)
                val candidates = jsonResponse.optJSONArray("candidates")
                val reply = candidates
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()

                if (!reply.isNullOrEmpty()) {
                    Result.success(reply)
                } else {
                    Result.failure(Exception("Empty response received from Gemini Core."))
                }
            } else {
                val errorMsg = try {
                    JSONObject(responseText).optJSONObject("error")?.optString("message") ?: "HTTP $responseCode"
                } catch (e: Exception) {
                    "HTTP Error $responseCode"
                }
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Network or API failure: ${e.localizedMessage ?: "Unknown error"}"))
        }
    }
}
