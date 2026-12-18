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
import android.speech.tts.Voice
import com.jarvis.ai.data.local.JarvisPreferences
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

class JarvisVoiceManager(
    private val context: Context,
    private val prefs: JarvisPreferences = JarvisPreferences(context.applicationContext)
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private var activeLanguageTag = "auto"
    private var isStreamsMutedForBeep = false
    private var savedMusicVolume = -1
    private var savedNotifVolume = -1
    private var savedSystemVolume = -1

    private var onFinalSpeechResult: ((String) -> Unit)? = null
    private var onSpeakCompletedCallback: (() -> Unit)? = null

    private val _voiceState = MutableStateFlow(VoiceEngineState.IDLE)
    val voiceState: StateFlow<VoiceEngineState> = _voiceState.asStateFlow()

    private val _isLiveSessionRunning = MutableStateFlow(false)
    val isLiveSessionRunning: StateFlow<Boolean> = _isLiveSessionRunning.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                configureGentlemanMaleVoice(Locale.UK, 0.84f, 0.93f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            _voiceState.value = VoiceEngineState.SPEAKING
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            _voiceState.value = VoiceEngineState.IDLE
                            val doneAction = onSpeakCompletedCallback
                            onSpeakCompletedCallback = null
                            doneAction?.invoke()
                            if (_isLiveSessionRunning.value) {
                                scheduleNextListen(300L)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            _voiceState.value = VoiceEngineState.IDLE
                            val doneAction = onSpeakCompletedCallback
                            onSpeakCompletedCallback = null
                            doneAction?.invoke()
                            if (_isLiveSessionRunning.value) {
                                scheduleNextListen(400L)
                            }
                        }
                    }
                })
            }
        }
    }

    private fun configureGentlemanMaleVoice(
        preferredLocale: Locale,
        customPitch: Float = 0.90f,
        customSpeechRate: Float = 0.86f
    ) {
        val engine = tts ?: return
        engine.language = preferredLocale

        try {
            val voices = engine.voices ?: emptySet()
            val available = voices.filter { v ->
                v.locale.language.equals(preferredLocale.language, ignoreCase = true) &&
                !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }

            val knownMaleIds = listOf(
                "en-gb-x-rjs", "en-gb-x-gbd", "en-gb-x-gbc",
                "en-us-x-tpd", "en-us-x-iom", "en-us-x-iol",
                "bn-bd-x-ban", "bn-in-x-bnm", "male"
            )
            val knownFemaleIds = listOf(
                "en-gb-x-gba", "en-gb-x-gbb", "en-gb-x-fis",
                "en-us-x-sfg", "en-us-x-tpf", "en-us-x-iob", "en-us-x-iog",
                "bn-bd-x-baf", "bn-in-x-bnf", "female"
            )

            val gentlemanVoice: Voice? = available.maxByOrNull { v ->
                var score = 0
                val name = v.name.lowercase(Locale.ROOT)
                val fullDesc = (v.name + " " + v.features.joinToString(" ")).lowercase(Locale.ROOT)

                if (knownMaleIds.any { fullDesc.contains(it) }) score += 200
                if (knownFemaleIds.any { fullDesc.contains(it) }) score -= 250
                if (v.locale.country.equals("GB", ignoreCase = true)) score += 35
                if (v.quality >= Voice.QUALITY_HIGH) score += 50
                if (v.quality == Voice.QUALITY_VERY_HIGH) score += 80
                if (name.contains("neural") || name.contains("wavenet") || name.contains("studio")) {
                    score += 60
                }
                score
            }

            if (gentlemanVoice != null) {
                engine.voice = gentlemanVoice
            }
        } catch (_: Exception) {
        }

        val safePitch = customPitch.coerceIn(0.82f, 1.0f)
        val safeRate = customSpeechRate.coerceIn(0.80f, 0.92f)
        engine.setPitch(safePitch)
        engine.setSpeechRate(safeRate)
    }

    fun setOnFinalSpeechListener(listener: (String) -> Unit) {
        this.onFinalSpeechResult = listener
    }

    fun startLiveConversation(
        languageTag: String = "auto",
        onFinalSpeech: ((String) -> Unit)? = null
    ) {
        this.activeLanguageTag = languageTag
        if (onFinalSpeech != null) {
            this.onFinalSpeechResult = onFinalSpeech
        }
        _errorMessage.value = null
        _isLiveSessionRunning.value = true
        stopSpeakingOnly()
        scheduleNextListen(80L)
    }

    fun stopAllVoiceActivity(manualStop: Boolean = true) {
        _isLiveSessionRunning.value = false
        onSpeakCompletedCallback = null
        mainHandler.removeCallbacksAndMessages(null)
        stopListeningInternal()
        stopSpeakingOnly()
        restoreAllAudioStreams()
        _audioLevel.value = 0f
        _voiceState.value = VoiceEngineState.IDLE
    }

    fun speakResponse(
        text: String,
        languageTag: String = "auto",
        pitch: Float = 0.90f,
        speechRate: Float = 0.86f,
        onDone: (() -> Unit)? = null
    ) {
        val cleanText = sanitizeTextForClearSpeech(text)
        if (cleanText.isEmpty()) {
            onDone?.invoke()
            if (_isLiveSessionRunning.value) scheduleNextListen(150L)
            return
        }

        stopListeningInternal()
        restoreAllAudioStreams()
        requestClearAudioFocus()

        if (!isTtsReady || tts == null) {
            onDone?.invoke()
            if (_isLiveSessionRunning.value) scheduleNextListen(200L)
            return
        }

        this.onSpeakCompletedCallback = onDone
        val hasBangla = cleanText.any { it in '\u0980'..'\u09FF' } || languageTag.startsWith("bn")
        val targetLocale = if (hasBangla) Locale("bn", "BD") else Locale.UK
        val naturalRate = (speechRate * 0.90f).coerceIn(0.80f, 0.92f)
        configureGentlemanMaleVoice(targetLocale, pitch, naturalRate)

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        val utteranceId = "jarvis_utt_${System.currentTimeMillis()}"
        _voiceState.value = VoiceEngineState.SPEAKING
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stopSpeakingOnly() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        if (_voiceState.value == VoiceEngineState.SPEAKING) {
            _voiceState.value = VoiceEngineState.IDLE
        }
    }

    private fun isSilenceCommand(spoken: String): Boolean {
        val lower = spoken.lowercase(Locale.getDefault()).trim()
        val stopPhrases = listOf(
            "silent", "go silent", "be silent", "stop listening",
            "mute", "quiet", "standby", "go to sleep",
            "চুপ", "চুপ থাকো", "চুপ করো", "সাইলেন্ট", "শোনা বন্ধ করো", "থামো"
        )
        return stopPhrases.any { lower == it || lower.contains(it) }
    }

    private fun sanitizeTextForClearSpeech(text: String): String {
        return text
            .replace(Regex("[*#_`~>|\\[\\]()]"), " ")
            .replace(Regex("https?://\\S+"), "")
            .replace("।", ". ")
            .replace(",", ", ")
            .replace("?", "? ")
            .replace("!", "! ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun scheduleNextListen(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        if (!_isLiveSessionRunning.value) return
        mainHandler.postDelayed({
            if (_isLiveSessionRunning.value) {
                beginSingleListenCycle()
            }
        }, delayMs)
    }

    private fun beginSingleListenCycle() {
        if (!_isLiveSessionRunning.value) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _errorMessage.value = "Speech recognition unavailable on this device."
            _isLiveSessionRunning.value = false
            _voiceState.value = VoiceEngineState.IDLE
            return
        }

        stopListeningInternal()
        muteAllAudioStreamsForBeep()

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _partialTranscript.value = ""
                        _voiceState.value = VoiceEngineState.LISTENING
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _audioLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _audioLevel.value = 0f
                        if (_voiceState.value == VoiceEngineState.LISTENING) {
                            _voiceState.value = VoiceEngineState.PROCESSING
                        }
                    }

                    override fun onError(error: Int) {
                        _audioLevel.value = 0f
                        if (!_isLiveSessionRunning.value) {
                            restoreAllAudioStreams()
                            _voiceState.value = VoiceEngineState.IDLE
                            return
                        }
                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            restoreAllAudioStreams()
                            _isLiveSessionRunning.value = false
                            _voiceState.value = VoiceEngineState.IDLE
                            _errorMessage.value = "Microphone permission required, Sir."
                        } else {
                            scheduleNextListen(120L)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        restoreAllAudioStreams()
                        _audioLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spokenText = matches?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = ""

                        if (spokenText.isNotEmpty()) {
                            if (isSilenceCommand(spokenText)) {
                                stopAllVoiceActivity(manualStop = true)
                                return
                            }
                            _voiceState.value = VoiceEngineState.PROCESSING
                            onFinalSpeechResult?.invoke(spokenText)
                        } else if (_isLiveSessionRunning.value) {
                            scheduleNextListen(100L)
                        } else {
                            _voiceState.value = VoiceEngineState.IDLE
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        _partialTranscript.value = partial
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val langPref = if (activeLanguageTag != "auto") activeLanguageTag else prefs.getVoiceLanguage()
            val recognitionLang = when {
                langPref.startsWith("bn") -> "bn-BD"
                langPref.startsWith("en") -> "en-GB"
                else -> Locale.getDefault().toLanguageTag()
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognitionLang)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 650L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
            }

            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            restoreAllAudioStreams()
            if (_isLiveSessionRunning.value) {
                scheduleNextListen(200L)
            } else {
                _voiceState.value = VoiceEngineState.IDLE
            }
        }
    }

    private fun stopListeningInternal() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun muteAllAudioStreamsForBeep() {
        if (isStreamsMutedForBeep) return
        try {
            savedMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            savedNotifVolume = audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
            savedSystemVolume = audioManager.getStreamVolume(AudioManager.STREAM_SYSTEM)

            val streams = intArrayOf(
                AudioManager.STREAM_MUSIC,
                AudioManager.STREAM_NOTIFICATION,
                AudioManager.STREAM_SYSTEM,
                AudioManager.STREAM_ALARM,
                AudioManager.STREAM_RING
            )
            for (stream in streams) {
                try {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
                } catch (_: Exception) {
                }
            }
            isStreamsMutedForBeep = true
        } catch (_: Exception) {
        }
    }

    private fun restoreAllAudioStreams() {
        if (!isStreamsMutedForBeep) return
        try {
            val streams = intArrayOf(
                AudioManager.STREAM_MUSIC,
                AudioManager.STREAM_NOTIFICATION,
                AudioManager.STREAM_SYSTEM,
                AudioManager.STREAM_ALARM,
                AudioManager.STREAM_RING
            )
            for (stream in streams) {
                try {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0)
                } catch (_: Exception) {
                }
            }

            if (savedMusicVolume > 0) audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, savedMusicVolume, 0)
            if (savedNotifVolume > 0) audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, savedNotifVolume, 0)
            if (savedSystemVolume > 0) audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM, savedSystemVolume, 0)
        } catch (_: Exception) {
        }
        isStreamsMutedForBeep = false
    }

    private fun requestClearAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                audioManager.requestAudioFocus(focusRequest)
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopAllVoiceActivity(manualStop = true)
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
