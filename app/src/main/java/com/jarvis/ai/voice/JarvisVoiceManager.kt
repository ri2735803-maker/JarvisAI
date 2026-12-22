package com.jarvis.ai.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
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
import java.io.ByteArrayOutputStream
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
    private var vadThread: Thread? = null
    @Volatile private var isVadMonitoring = false
    private var hasPlayedSessionStartBeep = false
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private var activeLanguageTag = "auto"
    private var isStreamsMutedForBeep = false
    private var savedMusicVolume = -1
    private var savedNotifVolume = -1
    private var savedSystemVolume = -1

    private var onFinalSpeechResult: ((String) -> Unit)? = null
    var onAudioCaptured: ((ByteArray) -> Unit)? = null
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
                            if (_isLiveSessionRunning.value) {
                                startSilentVoiceMonitor(bargeInMode = true)
                            }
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
        customPitch: Float = 0.96f,
        customSpeechRate: Float = 0.95f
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
        playSingleSessionStartTone()
        scheduleNextListen(120L)
    }

    fun stopAllVoiceActivity(manualStop: Boolean = true) {
        _isLiveSessionRunning.value = false
        stopSilentVoiceMonitor()
        onSpeakCompletedCallback = null
        mainHandler.removeCallbacksAndMessages(null)
        stopListeningInternal()
        stopSpeakingOnly()
_audioLevel.value = 0f
        _voiceState.value = VoiceEngineState.IDLE
    }

    fun speakResponse(
        text: String,
        languageTag: String = "auto",
        pitch: Float = 0.96f,
        speechRate: Float = 0.95f,
        onDone: (() -> Unit)? = null
    ) {
        val cleanText = sanitizeTextForClearSpeech(text)
        if (cleanText.isEmpty()) {
            onDone?.invoke()
            if (_isLiveSessionRunning.value) scheduleNextListen(150L)
            return
        }

        stopListeningInternal()
requestClearAudioFocus()

        if (!isTtsReady || tts == null) {
            onDone?.invoke()
            if (_isLiveSessionRunning.value) scheduleNextListen(200L)
            return
        }

        this.onSpeakCompletedCallback = onDone
        val hasBangla = cleanText.any { it in '\u0980'..'\u09FF' } || languageTag.startsWith("bn")
        val targetLocale = if (hasBangla) Locale("bn", "BD") else Locale.UK
        val naturalRate = speechRate.coerceIn(0.85f, 1.15f)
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

    private fun playSingleSessionStartTone() {
        try {
        } catch (_: Exception) {}
    }

    private fun scheduleNextListen(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        if (!_isLiveSessionRunning.value) return
        mainHandler.postDelayed({
            if (_isLiveSessionRunning.value) {
                startSilentVoiceMonitor()
            }
        }, delayMs)
    }

    private fun stopSilentVoiceMonitor() {
        isVadMonitoring = false
        try { vadThread?.interrupt() } catch (_: Exception) {}
        vadThread = null
    }

    private fun startSilentVoiceMonitor(bargeInMode: Boolean = false) {
        if (!_isLiveSessionRunning.value) return
        stopSilentVoiceMonitor()
        stopListeningInternal()
        if (!bargeInMode) {
            _partialTranscript.value = ""
            _voiceState.value = VoiceEngineState.LISTENING
        }
        isVadMonitoring = true
        vadThread = Thread {
            var recorder: AudioRecord? = null
            val pcmOut = ByteArrayOutputStream()
            try {
                val sampleRate = 16000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) {
                    isVadMonitoring = false
                    return@Thread
                }
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                isVadMonitoring = false
                return@Thread
            }
            val aec = try {
                if (android.media.audiofx.AcousticEchoCanceler.isAvailable()) {
                    android.media.audiofx.AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
                } else null
            } catch (_: Exception) { null }
            val ns = try {
                if (android.media.audiofx.NoiseSuppressor.isAvailable()) {
                    android.media.audiofx.NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
                } else null
            } catch (_: Exception) { null }

            try {
                recorder.startRecording()
                val shortBuf = ShortArray(minBuf / 2)
                val preBuffer = java.util.ArrayDeque<ByteArray>()
                var isRecordingSpeech = false
                var speechFrames = 0
                var silenceFrames = 0
                var ambientSum = 0.0
                var ambientCount = 0
                var ambientFloor = 160.0

                while (isVadMonitoring && _isLiveSessionRunning.value) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read > 0) {
                        var sum = 0.0
                        val frameBytes = ByteArray(read * 2)
                        for (i in 0 until read) {
                            val sample = shortBuf[i]
                            val v = sample.toDouble()
                            sum += v * v
                            frameBytes[i * 2] = (sample.toInt() and 0xFF).toByte()
                            frameBytes[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
                        }
                        val rms = kotlin.math.sqrt(sum / read)

                        if (!isRecordingSpeech && ambientCount < 6) {
                            ambientSum += rms
                            ambientCount++
                            ambientFloor = (ambientSum / ambientCount).coerceIn(110.0, 420.0)
                        }

                        val startThreshold = if (bargeInMode) {
                            maxOf(1650.0, ambientFloor * 4.2)
                        } else {
                            maxOf(340.0, ambientFloor * 2.15)
                        }
                        val stopThreshold = maxOf(250.0, ambientFloor * 1.45)
                        val framesNeeded = if (bargeInMode) 4 else 2

                        if (!bargeInMode || isRecordingSpeech) {
                            _audioLevel.value = ((rms - ambientFloor) / 1800.0).toFloat().coerceIn(0f, 1f)
                        }

                        if (!isRecordingSpeech) {
                            while (preBuffer.size >= 6) preBuffer.removeFirst()
                            preBuffer.addLast(frameBytes)

                            if (rms > startThreshold) {
                                speechFrames++
                                if (speechFrames >= framesNeeded) {
                                    isRecordingSpeech = true
                                    silenceFrames = 0
                                    pcmOut.reset()
                                    for (chunk in preBuffer) {
                                        pcmOut.write(chunk)
                                    }
                                    preBuffer.clear()
                                    if (bargeInMode) {
                                        mainHandler.post {
                                            stopSpeakingOnly()
                                            _voiceState.value = VoiceEngineState.LISTENING
                                        }
                                    }
                                }
                            } else {
                                speechFrames = 0
                            }
                        } else {
                            pcmOut.write(frameBytes)
                            if (rms < stopThreshold) {
                                silenceFrames++
                                if (silenceFrames >= 16 || pcmOut.size() > sampleRate * 2 * 15) {
                                    isVadMonitoring = false
                                    val wavData = pcmToWav(pcmOut.toByteArray(), sampleRate, 1, 16)
                                    mainHandler.post {
                                        _audioLevel.value = 0f
                                        if (_isLiveSessionRunning.value) {
                                            _voiceState.value = VoiceEngineState.PROCESSING
                                        }
                                        onAudioCaptured?.invoke(wavData)
                                        }
                                    }
                                    break
                                }
                            } else {
                                silenceFrames = 0
                            }
                        }
                    }
                }
            } finally {
                try { aec?.release() } catch (_: Exception) {}
                try { ns?.release() } catch (_: Exception) {}
            }
            } catch (_: Exception) {
            } finally {
                isVadMonitoring = false
                try { recorder?.stop() } catch (_: Exception) {}
                try { recorder?.release() } catch (_: Exception) {}
            }
        }.apply { isDaemon = true; start() }
    }

    private fun pcmToWav(pcm: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val totalDataLen = pcm.size + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte(); header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte(); header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte(); header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte(); header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte(); header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0
        header[20] = 1; header[21] = 0
        header[22] = channels.toByte(); header[23] = 0
        header[24] = (sampleRate and 0xff).toByte(); header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte(); header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte(); header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte(); header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = (channels * bitsPerSample / 8).toByte(); header[33] = 0
        header[34] = bitsPerSample.toByte(); header[35] = 0
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte(); header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        header[40] = (pcm.size and 0xff).toByte(); header[41] = ((pcm.size shr 8) and 0xff).toByte()
        header[42] = ((pcm.size shr 16) and 0xff).toByte(); header[43] = ((pcm.size shr 24) and 0xff).toByte()
        return header + pcm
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
