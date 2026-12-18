package com.jarvis.ai.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.jarvis.ai.data.local.JarvisPreferences
import com.jarvis.ai.service.JarvisVoiceForegroundService
import com.jarvis.ai.ui.components.JarvisCoreState
import java.util.Locale

class JarvisVoiceManager(
    private val context: Context,
    private val prefs: JarvisPreferences,
    private val onStateChanged: (JarvisCoreState) -> Unit,
    private val onSubtitleChanged: (String) -> Unit,
    private val onAudioLevelChanged: (Float) -> Unit,
    private val onUserSpeechFinalized: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var isSessionActive = false
    private var isCurrentlySpeaking = false
    private var audioFocusRequest: AudioFocusRequest? = null

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                textToSpeech?.language = Locale.US
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            isCurrentlySpeaking = true
                            onStateChanged(JarvisCoreState.SPEAKING)
                            onAudioLevelChanged(0.65f)
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            isCurrentlySpeaking = false
                            onAudioLevelChanged(0f)
                            if (isSessionActive) {
                                startListeningInternal()
                            } else {
                                onStateChanged(JarvisCoreState.IDLE)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            isCurrentlySpeaking = false
                            onAudioLevelChanged(0f)
                            if (isSessionActive) {
                                startListeningInternal()
                            } else {
                                onStateChanged(JarvisCoreState.IDLE)
                            }
                        }
                    }
                })
            }
        }
    }

    fun isVoiceSessionActive(): Boolean = isSessionActive

    fun startVoiceSession() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onSubtitleChanged("Speech Recognition service unavailable on this device, Sir.")
            onStateChanged(JarvisCoreState.IDLE)
            return
        }
        isSessionActive = true
        requestAudioFocus()
        try {
            JarvisVoiceForegroundService.start(context)
        } catch (_: Exception) {
        }
        val greeting = "Yes, Sir. I'm listening."
        onSubtitleChanged(greeting)
        speakResponse(greeting)
    }

    fun interruptSpeakingAndListen() {
        if (isCurrentlySpeaking) {
            textToSpeech?.stop()
            isCurrentlySpeaking = false
            onAudioLevelChanged(0f)
        }
        if (isSessionActive) {
            onSubtitleChanged("Interrupted. Listening, Sir...")
            startListeningInternal()
        }
    }

    fun stopVoiceSession(reason: String = "Voice session terminated, Sir.") {
        isSessionActive = false
        isCurrentlySpeaking = false
        mainHandler.removeCallbacksAndMessages(null)
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        try {
            JarvisVoiceForegroundService.stop(context)
        } catch (_: Exception) {
        }
        abandonAudioFocus()
        onAudioLevelChanged(0f)
        onStateChanged(JarvisCoreState.IDLE)
        onSubtitleChanged(reason)
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceState.value = VoiceEngineState.LISTENING
                _errorMessage.value = null
            }

            override fun onBeginningOfSpeech() {
                _voiceState.value = VoiceEngineState.LISTENING
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _audioLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _audioLevel.value = 0f
                _voiceState.value = VoiceEngineState.PROCESSING
            }

            override fun onError(error: Int) {
                _audioLevel.value = 0f
                isListeningActive = false
                val message = mapSpeechError(error)
                if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    _voiceState.value = VoiceEngineState.IDLE
                    if (continuousConversationMode && !isUserStopped) {
                        restartListeningWithDelay()
                    }
                } else {
                    _errorMessage.value = message
                    _voiceState.value = VoiceEngineState.IDLE
                }
            }

            override fun onResults(results: Bundle?) {
                _audioLevel.value = 0f
                isListeningActive = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spokenText = matches?.firstOrNull()?.trim().orEmpty()

                if (spokenText.isEmpty()) {
                    _voiceState.value = VoiceEngineState.IDLE
                    if (continuousConversationMode && !isUserStopped) {
                        restartListeningWithDelay()
                    }
                    return
                }

                _partialTranscript.value = ""
                _finalTranscript.value = spokenText

                if (isStopCommand(spokenText)) {
                    stopAllVoiceActivity(manualStop = true)
                    return
                }

                _voiceState.value = VoiceEngineState.IDLE
                onFinalSpeechCallback?.invoke(spokenText)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    _partialTranscript.value = partial
                    if (isStopCommand(partial)) {
                        stopAllVoiceActivity(manualStop = true)
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
    }

    fun speakResponse(text: String, speechRate: Float = 1.0f, pitch: Float = 1.0f) {
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isEmpty()) {
            _voiceState.value = VoiceEngineState.IDLE
            return
        }

        stopListeningInternal()
        isUserStopped = false

        if (!isTtsInitialized || textToSpeech == null) {
            _voiceState.value = VoiceEngineState.IDLE
            if (continuousConversationMode && !isUserStopped) {
                restartListeningWithDelay()
            }
            return
        }

        requestAudioFocus()
        val hasBanglaScript = cleanText.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (hasBanglaScript) Locale("bn", "BD") else Locale.US
        val langResult = textToSpeech?.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            textToSpeech?.setLanguage(Locale.ENGLISH)
        }

        textToSpeech?.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
        textToSpeech?.setPitch(pitch.coerceIn(0.6f, 1.5f))

        val utteranceId = "jarvis_utterance_${System.currentTimeMillis()}"
        _voiceState.value = VoiceEngineState.SPEAKING
        textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopAllVoiceActivity(manualStop: Boolean = true) {
        isUserStopped = manualStop
        if (manualStop) {
            continuousConversationMode = false
        }
        stopListeningInternal()
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        abandonAudioFocus()
        _audioLevel.value = 0f
        _partialTranscript.value = ""
        _voiceState.value = VoiceEngineState.IDLE
    }

    private fun stopListeningInternal() {
        isListeningActive = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun restartListeningWithDelay() {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (continuousConversationMode && !isUserStopped && _voiceState.value == VoiceEngineState.IDLE) {
                startListening(continuous = true)
            }
        }, 450L)
    }

    private fun isStopCommand(input: String): Boolean {
        val normalized = input.lowercase(Locale.ROOT).trim()
        val stopPhrases = listOf(
            "stop jarvis",
            "jarvis stop",
            "stop listening",
            "cancel",
            "থামো",
            "জারভিস থামো",
            "বন্ধ করো",
            "চুপ করো"
        )
        return stopPhrases.any { normalized == it || normalized.contains(it) }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("[*#_`~>]"), " ")
            .replace(Regex("https?://\\S+"), "link")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun mapSpeechError(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio recording error."
            SpeechRecognizer.ERROR_CLIENT -> "Speech client interrupted."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required, Sir."
            SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech network timeout."
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy."
            SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No voice detected."
            else -> "Voice recognition error ($errorCode)."
        }
    }

    private fun requestAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioFocusRequest = focusRequest
                audioManager.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopAllVoiceActivity(manualStop = true)
        mainHandler.removeCallbacksAndMessages(null)
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            textToSpeech?.shutdown()
            textToSpeech = null
        } catch (_: Exception) {
        }
        isTtsInitialized = false
    }
}
