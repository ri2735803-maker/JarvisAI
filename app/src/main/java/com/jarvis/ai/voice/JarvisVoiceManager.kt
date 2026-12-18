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

class JarvisVoiceManager(
    private val context: Context,
    private val prefs: JarvisPreferences
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private var isContinuousMode = false
    private var isCurrentlyListening = false
    private var isStreamsMutedForBeep = false
    private var savedMusicVolume = -1
    private var savedNotifVolume = -1
    private var savedSystemVolume = -1

    private var onFinalSpeechResult: ((String) -> Unit)? = null
    private var onListeningStateChanged: ((Boolean) -> Unit)? = null
    private var onSpeakingStateChanged: ((Boolean) -> Unit)? = null
    private var onVoiceError: ((String) -> Unit)? = null

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                configureGentlemanMaleVoice(Locale.UK)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            onSpeakingStateChanged?.invoke(true)
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            onSpeakingStateChanged?.invoke(false)
                            if (isContinuousMode) {
                                scheduleNextListen(320L)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            onSpeakingStateChanged?.invoke(false)
                            if (isContinuousMode) {
                                scheduleNextListen(450L)
                            }
                        }
                    }
                })
            }
        }
    }

    private fun configureGentlemanMaleVoice(preferredLocale: Locale) {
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

        engine.setPitch(0.84f)
        engine.setSpeechRate(0.93f)
    }

    fun setCallbacks(
        onResult: (String) -> Unit,
        onListening: (Boolean) -> Unit,
        onSpeaking: (Boolean) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        this.onFinalSpeechResult = onResult
        this.onListeningStateChanged = onListening
        this.onSpeakingStateChanged = onSpeaking
        this.onVoiceError = onError
    }

    fun startLiveConversation() {
        isContinuousMode = true
        stopSpeakingOnly()
        scheduleNextListen(120L)
    }

    fun stopLiveConversation() {
        isContinuousMode = false
        mainHandler.removeCallbacksAndMessages(null)
        stopListeningInternal()
        stopSpeakingOnly()
        restoreSystemStreams()
    }

    fun speak(rawText: String) {
        val cleanText = sanitizeTextForClearSpeech(rawText)
        if (cleanText.isEmpty()) {
            if (isContinuousMode) scheduleNextListen(250L)
            return
        }

        stopListeningInternal()
        restoreSystemStreams()
        requestClearAudioFocus()

        if (!isTtsReady || tts == null) {
            if (isContinuousMode) scheduleNextListen(350L)
            return
        }

        val hasBangla = cleanText.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (hasBangla) Locale("bn", "BD") else Locale.UK
        configureGentlemanMaleVoice(targetLocale)

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        val utteranceId = "jarvis_utt_${System.currentTimeMillis()}"
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stopSpeakingOnly() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        onSpeakingStateChanged?.invoke(false)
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
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun scheduleNextListen(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        if (!isContinuousMode) return
        mainHandler.postDelayed({
            if (isContinuousMode) {
                beginSingleListenCycle()
            }
        }, delayMs)
    }

    private fun beginSingleListenCycle() {
        if (!isContinuousMode) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onVoiceError?.invoke("Speech recognition service unavailable on this device.")
            isContinuousMode = false
            return
        }

        stopListeningInternal()
        muteSystemStreamsForBeep()

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isCurrentlyListening = true
                        _partialTranscript.value = ""
                        onListeningStateChanged?.invoke(true)
                        mainHandler.postDelayed({ restoreSystemStreams() }, 550L)
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {}

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        isCurrentlyListening = false
                        onListeningStateChanged?.invoke(false)
                    }

                    override fun onError(error: Int) {
                        isCurrentlyListening = false
                        onListeningStateChanged?.invoke(false)
                        restoreSystemStreams()

                        if (!isContinuousMode) return

                        when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                isContinuousMode = false
                                onVoiceError?.invoke("Microphone permission required, Sir.")
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                                scheduleNextListen(500L)
                            }
                            else -> {
                                scheduleNextListen(220L)
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        isCurrentlyListening = false
                        onListeningStateChanged?.invoke(false)
                        restoreSystemStreams()

                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spokenText = matches?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = ""

                        if (spokenText.isNotEmpty()) {
                            if (isSilenceCommand(spokenText)) {
                                stopLiveConversation()
                                return
                            }
                            onFinalSpeechResult?.invoke(spokenText)
                        } else if (isContinuousMode) {
                            scheduleNextListen(200L)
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

            val langPref = prefs.getVoiceLanguage()
            val recognitionLang = when (langPref) {
                "bn" -> "bn-BD"
                "en" -> "en-GB"
                else -> Locale.getDefault().toLanguageTag()
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognitionLang)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            }

            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            restoreSystemStreams()
            if (isContinuousMode) {
                scheduleNextListen(400L)
            }
        }
    }

    private fun stopListeningInternal() {
        isCurrentlyListening = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        onListeningStateChanged?.invoke(false)
    }

    private fun muteSystemStreamsForBeep() {
        if (isStreamsMutedForBeep) return
        try {
            savedMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            savedNotifVolume = audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
            savedSystemVolume = audioManager.getStreamVolume(AudioManager.STREAM_SYSTEM)

            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_MUTE, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_MUTE, 0)
            isStreamsMutedForBeep = true
        } catch (_: Exception) {
        }
    }

    private fun restoreSystemStreams() {
        if (!isStreamsMutedForBeep) return
        try {
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_UNMUTE, 0)
            audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_UNMUTE, 0)

            if (savedMusicVolume > 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, savedMusicVolume, 0)
            }
            if (savedNotifVolume > 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, savedNotifVolume, 0)
            }
            if (savedSystemVolume > 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM, savedSystemVolume, 0)
            }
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
        stopLiveConversation()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
