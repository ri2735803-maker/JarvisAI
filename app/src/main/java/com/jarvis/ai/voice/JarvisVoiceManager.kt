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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class VoiceEngineState {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING
}

class JarvisVoiceManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsInitialized = false
    private var isListeningActive = false
    private var isContinuousLiveActive = false
    private var isUserStopped = false
    private var activeLanguageTag = "auto"

    private var onFinalSpeechCallback: ((String) -> Unit)? = null

    private val _voiceState = MutableStateFlow(VoiceEngineState.IDLE)
    val voiceState: StateFlow<VoiceEngineState> = _voiceState.asStateFlow()

    private val _isLiveSessionRunning = MutableStateFlow(false)
    val isLiveSessionRunning: StateFlow<Boolean> = _isLiveSessionRunning.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsInitialized = true
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _voiceState.value = VoiceEngineState.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        abandonAudioFocus()
                        _voiceState.value = VoiceEngineState.IDLE
                        if (isContinuousLiveActive && !isUserStopped) {
                            scheduleNextListenTurn(delayMs = 500L)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        abandonAudioFocus()
                        _voiceState.value = VoiceEngineState.IDLE
                        if (isContinuousLiveActive && !isUserStopped) {
                            scheduleNextListenTurn(delayMs = 700L)
                        }
                    }
                })
            } else {
                isTtsInitialized = false
            }
        }
    }

    fun setOnFinalSpeechListener(listener: (String) -> Unit) {
        onFinalSpeechCallback = listener
    }

    fun startLiveConversation(languageTag: String = "auto") {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _errorMessage.value = "Speech recognition service unavailable."
            _voiceState.value = VoiceEngineState.IDLE
            _isLiveSessionRunning.value = false
            return
        }
        activeLanguageTag = languageTag
        isContinuousLiveActive = true
        isUserStopped = false
        _isLiveSessionRunning.value = true
        _errorMessage.value = null
        _partialTranscript.value = ""
        beginSingleListenCycle(playStartTone = true)
    }

    private fun beginSingleListenCycle(playStartTone: Boolean) {
        if (!isContinuousLiveActive || isUserStopped) return

        mainHandler.post {
            try {
                if (!playStartTone) {
                    muteSystemBeepTemporarily(true)
                }

                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                        setRecognitionListener(createRecognitionListener())
                    }
                } else if (isListeningActive) {
                    speechRecognizer?.cancel()
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
                    if (activeLanguageTag != "auto") {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguageTag)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLanguageTag)
                    } else {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                    }
                }

                isListeningActive = true
                _voiceState.value = VoiceEngineState.LISTENING
                speechRecognizer?.startListening(intent)

                if (!playStartTone) {
                    mainHandler.postDelayed({ muteSystemBeepTemporarily(false) }, 350L)
                }
            } catch (e: Exception) {
                muteSystemBeepTemporarily(false)
                isListeningActive = false
                _errorMessage.value = e.message ?: "Unable to access microphone."
                _voiceState.value = VoiceEngineState.IDLE
            }
        }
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
                _audioLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _audioLevel.value = 0f
                _voiceState.value = VoiceEngineState.PROCESSING
            }

            override fun onError(error: Int) {
                muteSystemBeepTemporarily(false)
                _audioLevel.value = 0f
                isListeningActive = false
                if (!isContinuousLiveActive || isUserStopped) {
                    _voiceState.value = VoiceEngineState.IDLE
                    return
                }
                if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_CLIENT
                ) {
                    _voiceState.value = VoiceEngineState.IDLE
                    scheduleNextListenTurn(delayMs = 550L)
                } else {
                    _errorMessage.value = "Voice standby."
                    _voiceState.value = VoiceEngineState.IDLE
                    scheduleNextListenTurn(delayMs = 1200L)
                }
            }

            override fun onResults(results: Bundle?) {
                muteSystemBeepTemporarily(false)
                _audioLevel.value = 0f
                isListeningActive = false
                val spokenText = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (spokenText.isEmpty()) {
                    _voiceState.value = VoiceEngineState.IDLE
                    if (isContinuousLiveActive && !isUserStopped) scheduleNextListenTurn(450L)
                    return
                }
                _partialTranscript.value = ""
                if (isStopCommand(spokenText)) {
                    stopAllVoiceActivity(manualStop = true)
                    return
                }
                _voiceState.value = VoiceEngineState.PROCESSING
                onFinalSpeechCallback?.invoke(spokenText)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotEmpty()) {
                    _partialTranscript.value = partial
                    if (isStopCommand(partial)) stopAllVoiceActivity(manualStop = true)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
    }

    fun speakResponse(text: String, speechRate: Float = 1.0f, pitch: Float = 1.0f) {
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isEmpty()) {
            _voiceState.value = VoiceEngineState.IDLE
            if (isContinuousLiveActive && !isUserStopped) scheduleNextListenTurn(400L)
            return
        }
        stopListeningInternal()
        isUserStopped = false
        if (!isTtsInitialized || textToSpeech == null) {
            _voiceState.value = VoiceEngineState.IDLE
            if (isContinuousLiveActive && !isUserStopped) scheduleNextListenTurn(500L)
            return
        }
        requestAudioFocus()
        val hasBangla = cleanText.any { it in '\u0980'..'\u09FF' }
        val locale = if (hasBangla) Locale("bn", "BD") else Locale.US
        val res = textToSpeech?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            textToSpeech?.setLanguage(Locale.ENGLISH)
        }
        textToSpeech?.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
        textToSpeech?.setPitch(pitch.coerceIn(0.6f, 1.5f))
        _voiceState.value = VoiceEngineState.SPEAKING
        textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
    }

    fun stopAllVoiceActivity(manualStop: Boolean = true) {
        isUserStopped = manualStop
        if (manualStop) {
            isContinuousLiveActive = false
            _isLiveSessionRunning.value = false
        }
        mainHandler.removeCallbacksAndMessages(null)
        muteSystemBeepTemporarily(false)
        stopListeningInternal()
        try { textToSpeech?.stop() } catch (_: Exception) {}
        abandonAudioFocus()
        _audioLevel.value = 0f
        _partialTranscript.value = ""
        _errorMessage.value = null
        _voiceState.value = VoiceEngineState.IDLE
    }

    private fun stopListeningInternal() {
        isListeningActive = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {}
    }

    private fun scheduleNextListenTurn(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (isContinuousLiveActive && !isUserStopped && _voiceState.value == VoiceEngineState.IDLE) {
                beginSingleListenCycle(playStartTone = false)
            }
        }, delayMs)
    }

    private fun muteSystemBeepTemporarily(mute: Boolean) {
        try {
            val dir = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
            audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, dir, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, dir, 0)
        } catch (_: Exception) {}
    }

    private fun isStopCommand(input: String): Boolean {
        val n = input.lowercase(Locale.ROOT).trim()
        return listOf("stop jarvis", "jarvis stop", "stop listening", "cancel", "থামো", "জারভিস থামো", "বন্ধ করো", "চুপ করো")
            .any { n == it || n.contains(it) }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw.replace(Regex("[*#_`~>]"), " ").replace(Regex("https?://\\S+"), "link").replace(Regex("\\s+"), " ").trim()
    }

    private fun requestAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).setOnAudioFocusChangeListener {}.build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        } catch (_: Exception) {}
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }

    fun release() {
        stopAllVoiceActivity(manualStop = true)
        try { speechRecognizer?.destroy(); speechRecognizer = null } catch (_: Exception) {}
        try { textToSpeech?.shutdown(); textToSpeech = null } catch (_: Exception) {}
        isTtsInitialized = false
    }
}

    fun speakResponse(text: String, speechRate: Float = 1.0f, pitch: Float = 1.0f) {
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isEmpty()) {
            _voiceState.value = VoiceEngineState.IDLE
            if (isContinuousLiveActive && !isUserStopped) scheduleNextListenTurn(400L)
            return
        }
        stopListeningInternal()
        isUserStopped = false
        if (!isTtsInitialized || textToSpeech == null) {
            _voiceState.value = VoiceEngineState.IDLE
            if (isContinuousLiveActive && !isUserStopped) scheduleNextListenTurn(500L)
            return
        }
        requestAudioFocus()
        val hasBangla = cleanText.any { it in '\u0980'..'\u09FF' }
        val locale = if (hasBangla) Locale("bn", "BD") else Locale.US
        val res = textToSpeech?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            textToSpeech?.setLanguage(Locale.ENGLISH)
        }
        textToSpeech?.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
        textToSpeech?.setPitch(pitch.coerceIn(0.6f, 1.5f))
        _voiceState.value = VoiceEngineState.SPEAKING
        textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
    }

    fun stopAllVoiceActivity(manualStop: Boolean = true) {
        isUserStopped = manualStop
        if (manualStop) {
            isContinuousLiveActive = false
            _isLiveSessionRunning.value = false
        }
        mainHandler.removeCallbacksAndMessages(null)
        muteSystemBeepTemporarily(false)
        stopListeningInternal()
        try { textToSpeech?.stop() } catch (_: Exception) {}
        abandonAudioFocus()
        _audioLevel.value = 0f
        _partialTranscript.value = ""
        _errorMessage.value = null
        _voiceState.value = VoiceEngineState.IDLE
    }

    private fun stopListeningInternal() {
        isListeningActive = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {}
    }

    private fun scheduleNextListenTurn(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (isContinuousLiveActive && !isUserStopped && _voiceState.value == VoiceEngineState.IDLE) {
                beginSingleListenCycle(playStartTone = false)
            }
        }, delayMs)
    }

    private fun muteSystemBeepTemporarily(mute: Boolean) {
        try {
            val dir = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
            audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, dir, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, dir, 0)
        } catch (_: Exception) {}
    }

    private fun isStopCommand(input: String): Boolean {
        val n = input.lowercase(Locale.ROOT).trim()
        return listOf("stop jarvis", "jarvis stop", "stop listening", "cancel", "থামো", "জারভিস থামো", "বন্ধ করো", "চুপ করো")
            .any { n == it || n.contains(it) }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw.replace(Regex("[*#_`~>]"), " ").replace(Regex("https?://\\S+"), "link").replace(Regex("\\s+"), " ").trim()
    }

    private fun requestAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).setOnAudioFocusChangeListener {}.build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        } catch (_: Exception) {}
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }

    fun release() {
        stopAllVoiceActivity(manualStop = true)
        try { speechRecognizer?.destroy(); speechRecognizer = null } catch (_: Exception) {}
        try { textToSpeech?.shutdown(); textToSpeech = null } catch (_: Exception) {}
        isTtsInitialized = false
    }
}
