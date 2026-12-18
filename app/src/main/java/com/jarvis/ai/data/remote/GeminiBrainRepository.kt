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

        val apiKey = prefs.getApiKey().trim()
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

    private fun resolveCandidateModels(apiKey: String): List<String> {
        val ordered = LinkedHashSet<String>()
        cachedWorkingModel?.takeIf { it.isNotBlank() }?.let { ordered.add(it) }

        val saved = prefs.getModelName().trim()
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
        val found = mutableListOf<String>()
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
                setRequestProperty("x-goog-api-key", apiKey)
                connectTimeout = 8000
                readTimeout = 8000
            }

            if (conn.responseCode in 200..299) {
                val raw = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                val models = JSONObject(raw).optJSONArray("models") ?: JSONArray()
                for (i in 0 until models.length()) {
                    val item = models.optJSONObject(i) ?: continue
                    val fullName = item.optString("name", "")
                    val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                    var supportsGenerate = false
                    for (m in 0 until methods.length()) {
                        if (methods.optString(m) == "generateContent") {
                            supportsGenerate = true
                            break
                        }
                    }
                    if (supportsGenerate && fullName.startsWith("models/gemini")) {
                        found.add(fullName.removePrefix("models/"))
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
        return found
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

            val systemText = "You are JARVIS AI, an intelligent, respectful, concise personal Android AI assistant created by MD Siyam Taj. Always address the user respectfully as Sir. Reply in the same language the user speaks (Bangla, English, or Banglish)."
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
                .put("temperature", 0.7)
                .put("maxOutputTokens", 1024)

            val requestBody = JSONObject()
                .put("systemInstruction", systemInstructionObj)
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)

            connection = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
                connectTimeout = 15000
                readTimeout = 25000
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
                val candidates = json.optJSONArray("candidates")
                val firstCandidate = candidates?.optJSONObject(0)
                val content = firstCandidate?.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                val replyText = parts?.optJSONObject(0)?.optString("text", "")?.trim().orEmpty()

                if (replyText.isNotEmpty()) {
                    Result.success(replyText)
                } else {
                    Result.failure(Exception("Empty response from $modelId."))
                }
            } else {
                Result.failure(Exception(extractSafeErrorMessage(rawResponse, code)))
            }
        } catch (_: UnknownHostException) {
            Result.failure(Exception("Network Error: No internet connection, Sir."))
        } catch (e: Exception) {
            Result.failure(Exception("Connection interrupted: ${e.localizedMessage ?: "Unknown error"}"))
        } finally {
            connection?.disconnect()
        }
    }

    private fun extractSafeErrorMessage(rawError: String, statusCode: Int): String {
        val parsedMessage = try {
            JSONObject(rawError).optJSONObject("error")?.optString("message", "").orEmpty()
        } catch (_: Exception) {
            ""
        }

        return when (statusCode) {
            400 -> "Bad Request: ${parsedMessage.take(120)}"
            401 -> "Unauthorized: Invalid Gemini API key, Sir."
            403 -> "Access Denied: API key does not have permission, Sir."
            404 -> "Model not found for this API key."
            429 -> "Rate limit reached. Trying next available model..."
            500, 503 -> "Google AI server busy. Trying next model..."
            else -> "HTTP $statusCode error from Gemini API."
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
