package com.jarvis.ai.data.local

import android.content.Context
import android.content.SharedPreferences

class JarvisPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("jarvis_secure_vault", Context.MODE_PRIVATE)

    fun saveApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
    }

    fun getApiKey(): String {
        return prefs.getString(KEY_GEMINI_API, "") ?: ""
    }

    fun hasApiKey(): Boolean {
        return getApiKey().isNotBlank()
    }

    fun saveModelName(model: String) {
        prefs.edit().putString(KEY_MODEL_NAME, model).apply()
    }

    fun getModelName(): String {
        return prefs.getString(KEY_MODEL_NAME, "gemini-2.5-flash") ?: "gemini-2.5-flash"
    }

    companion object {
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_MODEL_NAME = "gemini_model_name"
    }
}
