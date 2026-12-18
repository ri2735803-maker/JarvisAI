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
