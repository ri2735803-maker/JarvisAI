package com.jarvis.ai.data.local

import android.content.Context
import android.content.SharedPreferences

class JarvisPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("jarvis_secure_vault", Context.MODE_PRIVATE)

    fun saveApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
    }

    fun getApiKey(): String = prefs.getString(KEY_GEMINI_API, "") ?: ""

    fun hasApiKey(): Boolean = getApiKey().isNotBlank()

    fun saveModelName(model: String) {
        prefs.edit().putString(KEY_MODEL_NAME, model).apply()
    }

    fun getModelName(): String = prefs.getString(KEY_MODEL_NAME, "gemini-2.5-flash") ?: "gemini-2.5-flash"

    fun saveVoiceSpeed(speed: Float) {
        prefs.edit().putFloat(KEY_VOICE_SPEED, speed.coerceIn(0.6f, 1.8f)).apply()
    }

    fun getVoiceSpeed(): Float = prefs.getFloat(KEY_VOICE_SPEED, 1.0f)

    fun saveVoicePitch(pitch: Float) {
        prefs.edit().putFloat(KEY_VOICE_PITCH, pitch.coerceIn(0.6f, 1.5f)).apply()
    }

    fun getVoicePitch(): Float = prefs.getFloat(KEY_VOICE_PITCH, 0.95f)

    fun saveVoiceLanguage(langTag: String) {
        prefs.edit().putString(KEY_VOICE_LANG, langTag).apply()
    }

    fun getVoiceLanguage(): String = prefs.getString(KEY_VOICE_LANG, "auto") ?: "auto"

    fun setReducedAnimation(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_ANIM, enabled).apply()
    }

    fun isReducedAnimation(): Boolean = prefs.getBoolean(KEY_REDUCED_ANIM, false)

    companion object {
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_MODEL_NAME = "gemini_model_name"
        private const val KEY_VOICE_SPEED = "voice_speed"
        private const val KEY_VOICE_PITCH = "voice_pitch"
        private const val KEY_VOICE_LANG = "voice_lang"
        private const val KEY_REDUCED_ANIM = "reduced_animation"
    }
}
