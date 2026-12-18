package com.jarvis.ai.data.remote

import android.net.Uri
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
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GeminiBrainRepository(private val prefs: JarvisPreferences) {

    companion object {
        private val conversationHistory = mutableListOf<Pair<String, String>>()
        private const val MAX_HISTORY_TURNS = 10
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

        val apiKey = prefs.getGeminiApiKey().trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.success(generateLocalSmartReply(cleanPrompt))
        }

        val candidateModels = resolveCandidateModels(apiKey)
        var lastError = "Unable to reach Gemini service."

        for (modelId in candidateModels) {
            val attempt = callGenerateContent(apiKey, modelId, cleanPrompt, includeContext)
            if (attempt.isSuccess) {
                cachedWorkingModel = modelId
                val replyText = attempt.getOrThrow()
                if (includeContext) {
                    conversationHistory.add("user" to cleanPrompt)
                    conversationHistory.add("model" to replyText)
                    while (conversationHistory.size > MAX_HISTORY_TURNS * 2) {
                        conversationHistory.removeAt(0)
                    }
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

    private fun resolveCandidateModels(apiKey: String): List<String> {
        val ordered = LinkedHashSet<String>()
        cachedWorkingModel?.takeIf { it.isNotBlank() }?.let { ordered.add(it) }

        val saved = prefs.getSelectedModel().trim()
        if (saved.isNotBlank()) ordered.add(saved)

        val discovered = fetchLiveModelsFromApi(apiKey)
        ordered.addAll(discovered)

        ordered.addAll(
            listOf(
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite",
                "gemini-2.5-pro",
                "gemini-2.0-flash",
                "gemini-flash-latest",
                "gemini-pro-latest"
            )
        )
        return ordered.toList()
    }

    private fun fetchLiveModelsFromApi(apiKey: String): List<String> {
        val validModels = mutableListOf<String>()
        var conn: HttpURLConnection? = null
        try {
            val uri = Uri.Builder()
                .scheme("https")
                .authority(apiHost())
                .appendPath("v1beta")
                .appendPath("models")
                .build()
            conn = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("x-goog-api-key", apiKey)
            }
            if (conn.responseCode in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val root = JSONObject(body)
                val models = root.optJSONArray("models") ?: JSONArray()
                val flashCandidates = mutableListOf<String>()
                val otherCandidates = mutableListOf<String>()

                for (i in 0 until models.length()) {
                    val item = models.optJSONObject(i) ?: continue
                    val rawName = item.optString("name", "")
                    val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                    var supportsGenerate = false
                    for (m in 0 until methods.length()) {
                        if (methods.optString(m) == "generateContent") {
                            supportsGenerate = true
                            break
                        }
                    }
                    if (!supportsGenerate) continue

                    val cleanId = rawName.removePrefix("models/")
                    if (cleanId.contains("embedding") || cleanId.contains("imagen") || cleanId.contains("veo") || cleanId.contains("tts")) {
                        continue
                    }
                    if (cleanId.contains("flash")) {
                        flashCandidates.add(cleanId)
                    } else if (cleanId.contains("gemini")) {
                        otherCandidates.add(cleanId)
                    }
                }
                validModels.addAll(flashCandidates)
                validModels.addAll(otherCandidates)
            }
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
        return validModels
    }

    private fun callGenerateContent(
        apiKey: String,
        modelId: String,
        prompt: String,
        systemInstruction: String
    ): BrainResult {
        val uri = Uri.Builder()
            .scheme("https")
            .authority("https://googleapis.com")
            .appendPath("v1beta")
            .appendPath("models")
            .appendEncodedPath("$modelId:generateContent")
            .build()

        val systemPart = JSONObject().put("text", systemInstruction)
        val systemInstructionObj = JSONObject().put("parts", JSONArray().put(systemPart))

        val contentsArray = JSONArray()
        for (turn in conversationHistory) {
            val partObj = JSONObject().put("text", turn.second)
            val contentObj = JSONObject()
                .put("role", turn.first)
                .put("parts", JSONArray().put(partObj))
            contentsArray.put(contentObj)
        }

        val currentUserPart = JSONObject().put("text", prompt)
        val currentUserContent = JSONObject()
            .put("role", "user")
            .put("parts", JSONArray().put(currentUserPart))
        contentsArray.put(currentUserContent)

        val generationConfig = JSONObject()
            .put("temperature", 0.7)
            .put("maxOutputTokens", 1024)

        val requestBody = JSONObject()
            .put("systemInstruction", systemInstructionObj)
            .put("contents", contentsArray)
            .put("generationConfig", generationConfig)

        val connection = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
            connectTimeout = 15000
            readTimeout = 25000
            doOutput = true
        }

        return try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val rawResponse = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                val json = JSONObject(rawResponse)
                val candidates = json.optJSONArray("candidates")
                val firstCandidate = candidates?.optJSONObject(0)
                val content = firstCandidate?.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                val replyText = parts?.optJSONObject(0)?.optString("text", "")?.trim().orEmpty()

                if (replyText.isNotEmpty()) {
                    BrainResult.Success(replyText, modelId)
                } else {
                    BrainResult.Error("Empty response received from model $modelId, Sir.", code)
                }
            } else {
                val safeMsg = extractSafeErrorMessage(rawResponse, code)
                val tryNext = code == 404 || code == 429 || code == 503
                BrainResult.Error(safeMsg, code, shouldTryNextModel = tryNext)
            }
        } catch (e: Exception) {
            BrainResult.Error("Network connection interrupted, Sir. Please check your internet.", 0, shouldTryNextModel = false)
        } finally {
            connection.disconnect()
        }
    }

    private fun extractSafeErrorMessage(rawError: String, statusCode: Int): String {
        val parsedMessage = try {
            JSONObject(rawError).optJSONObject("error")?.optString("message", "").orEmpty()
        } catch (_: Exception) {
            ""
        }

        return when (statusCode) {
            400 -> "Invalid request sent to Gemini API, Sir. ${parsedMessage.take(120)}"
            401, 403 -> "Invalid or unauthorized API key, Sir. Please verify your key in API Configuration."
            404 -> "Selected AI model is unavailable for this API key, Sir."
            429 -> "API rate limit reached, Sir. Please wait a moment and try again."
            500, 503 -> "Google AI servers are temporarily busy, Sir."
            else -> "AI request failed (HTTP $statusCode), Sir."
        }
    }

    fun generateLocalSmartReply(userInput: String, isOfflineMode: Boolean = false): String {
        val clean = userInput.trim()
        val lower = clean.lowercase(Locale.getDefault())
        val isBangla = clean.any { it in '\u0980'..'\u09FF' }

        val reply = when {
            lower.contains("hello") || lower.contains("hi") || lower.contains("hey") ||
            clean.contains("হ্যালো") || clean.contains("হাই") || lower.contains("assalamu") || clean.contains("সালাম") -> {
                if (isBangla) {
                    "স্বাগতম Sir! আমি JARVIS AI। এখন লোকাল স্মার্ট মোডে আছি—আপনাকে কীভাবে সাহায্য করতে পারি?"
                } else {
                    "At your service, Sir. I am running in Local Smart Core mode. How may I assist you?"
                }
            }
            lower.contains("who are you") || lower.contains("your name") ||
            clean.contains("তুমি কে") || clean.contains("তোমার নাম") -> {
                if (isBangla) {
                    "আমি JARVIS AI, Sir—আপনার ব্যক্তিগত অ্যান্ড্রয়েড এআই অ্যাসিস্ট্যান্ট।"
                } else {
                    "I am JARVIS AI, Sir—your personal Android artificial intelligence assistant."
                }
            }
            lower.contains("time") || clean.contains("সময়") || clean.contains("কয়টা বাজে") -> {
                val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                if (isBangla) "এখন সময় $timeStr, Sir।" else "The current time is $timeStr, Sir."
            }
            lower.contains("date") || lower.contains("today") || clean.contains("তারিখ") || clean.contains("আজ কি বার") -> {
                val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
                if (isBangla) "আজ $dateStr, Sir।" else "Today is $dateStr, Sir."
            }
            else -> {
                val modeNote = if (isOfflineMode) {
                    if (isBangla) "অফলাইন মোড চালু আছে" else "Offline Mode is active"
                } else {
                    if (isBangla) "API Key এখনো যুক্ত করা হয়নি" else "no Gemini API Key is configured yet"
                }
                if (isBangla) {
                    "বুঝেছি Sir। বর্তমানে $modeNote, তাই আমি পূর্ণ অনলাইন উত্তর দিতে পারছি না। পূর্ণ এআই সুবিধার জন্য মেনু থেকে API Configuration-এ আপনার Gemini API Key যুক্ত করুন।"
                } else {
                    "Understood, Sir. Because $modeNote, I am operating on my Local Smart Core. Please add your Gemini API Key in API Configuration for full cloud intelligence."
                }
            }
        }

        recordTurn(clean, reply)
        return reply
    }
}
