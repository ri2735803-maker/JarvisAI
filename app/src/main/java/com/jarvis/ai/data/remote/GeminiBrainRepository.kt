package com.jarvis.ai.data.remote

import android.net.Uri
import android.util.Base64
import com.jarvis.ai.data.local.JarvisPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GeminiBrainRepository(private val prefs: JarvisPreferences) {

    companion object {
        private val conversationHistory = mutableListOf<Pair<String, String>>()
        private const val MAX_HISTORY_TURNS = 8
        private var cachedWorkingModel: String? = null
    }

    fun clearConversationContext() {
        conversationHistory.clear()
    }

    fun getContextCount(): Int = conversationHistory.size / 2

    private fun apiHost(): String = "generativelanguage" + ".googleapis.com"

    suspend fun askJarvis(userPrompt: String, includeContext: Boolean = true): Result<String> = withContext(Dispatchers.IO) {
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Empty prompt"))
        }

        val apiKey = prefs.getApiKey().trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.success(generateLocalSmartReply(cleanPrompt))
        }

        val candidateModels = resolveFastCandidateModels()
        var lastError = "Unable to reach Gemini service."

        for (modelId in candidateModels) {
            val attempt = callGenerateContent(apiKey, modelId, cleanPrompt, includeContext)
            if (attempt.isSuccess) {
                cachedWorkingModel = modelId
                val replyText = attempt.getOrThrow()
                if (includeContext) {
                    recordTurn(cleanPrompt, replyText)
                }
                return@withContext Result.success(replyText)
            } else {
                val msg = attempt.exceptionOrNull()?.message ?: "Error"
                lastError = msg
                if (msg.startsWith("Unauthorized") || msg.startsWith("Access Denied") || msg.startsWith("Network Error")) {
                    return@withContext Result.failure(Exception(msg))
                }
            }
        }

        return@withContext Result.failure(Exception(lastError))
    }

    private fun recordTurn(userText: String, modelText: String) {
        conversationHistory.add("user" to userText)
        conversationHistory.add("model" to modelText)
        while (conversationHistory.size > MAX_HISTORY_TURNS * 2) {
            conversationHistory.removeAt(0)
        }
    }

    private fun resolveFastCandidateModels(): List<String> {
        val ordered = LinkedHashSet<String>()
        cachedWorkingModel?.takeIf { it.isNotBlank() }?.let { ordered.add(it) }
        ordered.add("gemini-2.5-flash")
        ordered.add("gemini-2.5-flash-lite")
        ordered.add("gemini-2.0-flash")
        ordered.add("gemini-3-flash-preview")
        ordered.add("gemini-3.1-flash-lite-preview")
        ordered.add("gemini-3.1-pro-preview")
        val saved = prefs.getModelName().trim()
        if (saved.isNotBlank()) ordered.add(saved)
        return ordered.toList()
    }

    private fun callGenerateContent(
        apiKey: String,
        modelId: String,
        prompt: String,
        includeContext: Boolean
    ): Result<String> {
        var connection: HttpURLConnection? = null
        return try {
            val uri = Uri.Builder()
                .scheme("https")
                .authority(apiHost())
                .appendPath("v1beta")
                .appendPath("models")
                .appendEncodedPath("$modelId:generateContent")
                .build()

            val systemText = "You are JARVIS AI, a polite, intelligent personal Android assistant created by MD Siyam Taj. Address the user as Sir. Keep answers concise (1 to 3 short sentences) for fast, clear voice delivery. CRITICAL LANGUAGE RULE: If the user speaks or types in Bangla OR Banglish (Bangla written in English letters like 'kemon acho' or 'kotha bolo'), ALWAYS reply in pure Bengali script (বাংলা অক্ষরে), NEVER write Bengali words using English letters. If the user writes in pure English, reply in clear English."
            val systemInstructionObj = JSONObject().put(
                "parts",
                JSONArray().put(JSONObject().put("text", systemText))
            )

            val contentsArray = JSONArray()
            if (includeContext) {
                for (turn in conversationHistory) {
                    val contentObj = JSONObject()
                        .put("role", turn.first)
                        .put("parts", JSONArray().put(JSONObject().put("text", turn.second)))
                    contentsArray.put(contentObj)
                }
            }

            val currentUserContent = JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            contentsArray.put(currentUserContent)

            val generationConfig = JSONObject()
                .put("temperature", 0.6)
                .put("maxOutputTokens", 350)

            val requestBody = JSONObject()
                .put("systemInstruction", systemInstructionObj)
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)

            connection = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
                connectTimeout = 8000
                readTimeout = 12000
                doOutput = true
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val rawResponse = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                val json = JSONObject(rawResponse)
                val replyText = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    ?.trim()
                    .orEmpty()

                if (replyText.isNotEmpty()) {
                    Result.success(replyText)
                } else {
                    Result.failure(Exception("Empty response from $modelId."))
                }
            } else {
                val parsed = try {
                    JSONObject(rawResponse).optJSONObject("error")?.optString("message", "").orEmpty()
                } catch (_: Exception) {
                    ""
                }
                Result.failure(Exception("HTTP $code: ${parsed.take(100)}"))
            }
        } catch (_: UnknownHostException) {
            Result.failure(Exception("Network Error: No internet connection, Sir."))
        } catch (e: Exception) {
            Result.failure(Exception("Connection interrupted: ${e.localizedMessage ?: "Error"}"))
        } finally {
            connection?.disconnect()
        }
    }


    suspend fun askJarvisAudio(
        wavBytes: ByteArray
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = prefs.getApiKey().trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.success("জি Sir, আমি শুনছি। পূর্ণ উত্তরের জন্য API Configuration-এ আপনার Gemini API Key যুক্ত করুন।")
        }
        val base64Audio = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
        val candidateModels = resolveFastCandidateModels()
        var lastError = "Unable to reach Gemini audio service."
        for (modelId in candidateModels) {
            val attempt = callGenerateAudioContent(apiKey, modelId, base64Audio)
            if (attempt.isSuccess) {
                cachedWorkingModel = modelId
                val replyText = attempt.getOrThrow()
                recordTurn("[Voice Audio]", replyText)
                return@withContext Result.success(replyText)
            } else {
                lastError = attempt.exceptionOrNull()?.message ?: "Error"
            }
        }
        return@withContext Result.failure(Exception(lastError))
    }

    private fun callGenerateAudioContent(
        apiKey: String,
        modelId: String,
        base64Audio: String
    ): Result<String> {
        var connection: HttpURLConnection? = null
        return try {
            val encodedKey = java.net.URLEncoder.encode(apiKey, "UTF-8")
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$encodedKey"
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val sysInst = JSONObject().put(
                "parts",
                JSONArray().put(
                    JSONObject().put(
                        "text",
                        "You are JARVIS, an intelligent personal AI assistant developed by MD Siyam Taj. Listen to the user's voice audio carefully. If the user speaks Bangla or Banglish, ALWAYS reply in natural, pure Bengali script (বাংলা লিপি) so Text-to-Speech pronounces it clearly. If the user says stop, silent, mute, or চুপ, reply strictly with: __STOP_VOICE__ Device Control Capability: When the user asks to perform a phone action, append EXACTLY ONE action tag at the end of your reply: [ACTION:OPEN_APP|<app name>], [ACTION:TORCH|ON] or [ACTION:TORCH|OFF], [ACTION:VOLUME|UP|DOWN|MUTE|0-100], [ACTION:BRIGHTNESS|HIGH|MEDIUM|LOW|5-100], [ACTION:SETTINGS|WIFI|BLUETOOTH|DISPLAY|BATTERY|SOUND|LOCATION|GENERAL], [ACTION:YOUTUBE|<search query>], or [ACTION:CALL|<contact name or number with optional SIM 1 or SIM 2>], [ACTION:TAP|<visible button, video title, Like, Send, or group name>], [ACTION:TYPE|<text to type>], [ACTION:SCROLL|DOWN|UP], [ACTION:NAV|BACK|HOME], or [ACTION:WHATSAPP|<contact name or number>|<message text>]. Always append the matching tag when asked to call, tap, type, scroll, or send WhatsApp messages. Reply naturally in Bengali script alongside the tag."
                    )
                )
            )
            val userParts = JSONArray()
                .put(JSONObject().put("text", "Respond concisely and naturally to this voice command."))
                .put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "audio/wav")
                            .put("data", base64Audio)
                    )
                )
            val body = JSONObject()
                .put("system_instruction", sysInst)
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", userParts)))
                .put("generationConfig", JSONObject().put("temperature", 0.65).put("maxOutputTokens", 512))
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                val candidates = JSONObject(raw).optJSONArray("candidates")
                val text = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    ?.trim()
                    .orEmpty()
                if (text.isNotEmpty()) Result.success(text) else Result.failure(Exception("Empty audio reply"))
            } else {
                Result.failure(Exception("HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Network error"))
        } finally {
            connection?.disconnect()
        }
    }

    fun generateLocalSmartReply(userInput: String, isOfflineMode: Boolean = false): String {
        val clean = userInput.trim()
        val lower = clean.lowercase(Locale.getDefault())
        val isBangla = clean.any { it in '\u0980'..'\u09FF' } ||
            listOf("kotha", "kemon", "tumi", "ami", "ki", "koro", "bolo").any { lower.contains(it) }

        val reply = when {
            lower.contains("time") || clean.contains("সময়") || lower.contains("koyta") -> {
                val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                if (isBangla) "এখন সময় $timeStr, Sir।" else "The current time is $timeStr, Sir."
            }
            else -> {
                if (isBangla) {
                    "জি Sir, আমি শুনছি। অফলাইন মোড চালু আছে, তাই পূর্ণ উত্তরের জন্য API Configuration-এ আপনার Gemini API Key যুক্ত করুন।"
                } else {
                    "At your service, Sir. Please configure your Gemini API Key in settings for full cloud intelligence."
                }
            }
        }

        recordTurn(clean, reply)
        return reply
    }
}
