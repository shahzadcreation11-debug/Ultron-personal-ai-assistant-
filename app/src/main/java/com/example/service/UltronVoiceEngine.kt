package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.LanguageMode
import com.example.model.VoicePersona
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "UltronVoiceEngine"

class UltronVoiceEngine(private val context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var pendingStartRunnable: Runnable? = null
    private var hasRetriedWithFallbackLocale = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _micError = MutableStateFlow<String?>(null)
    val micError: StateFlow<String?> = _micError.asStateFlow()

    private val _speechAvailable = MutableStateFlow(SpeechRecognizer.isRecognitionAvailable(context))
    val speechAvailable: StateFlow<Boolean> = _speechAvailable.asStateFlow()

    private val completionCallbacks = ConcurrentHashMap<String, () -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    utteranceId?.let { id ->
                        completionCallbacks.remove(id)?.let { cb ->
                            mainHandler.post { cb() }
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    utteranceId?.let { id ->
                        completionCallbacks.remove(id)?.let { cb ->
                            mainHandler.post { cb() }
                        }
                    }
                }
            })
        }
    }

    fun clearMicError() {
        _micError.value = null
    }

    fun speak(
        text: String,
        persona: VoicePersona,
        languageMode: LanguageMode,
        onDone: (() -> Unit)? = null,
    ) {
        if (!ttsReady) {
            _isSpeaking.value = false
            onDone?.let { mainHandler.post(it) }
            return
        }
        val clean = stripMarkdownForSpeech(text)
        if (clean.isBlank()) {
            _isSpeaking.value = false
            onDone?.let { mainHandler.post(it) }
            return
        }

        val hasDevanagari = clean.any { it in '\u0900'..'\u097F' }
        val locale = when {
            languageMode == LanguageMode.HI || hasDevanagari -> Locale("hi", "IN")
            languageMode == LanguageMode.EN -> Locale.US
            else -> Locale("en", "IN")
        }
        val utteranceId = UUID.randomUUID().toString()
        if (onDone != null) completionCallbacks[utteranceId] = onDone
        runCatching {
            tts?.language = locale
            tts?.setPitch(persona.pitch)
            tts?.setSpeechRate(persona.rate)
            val result = tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                _isSpeaking.value = false
                completionCallbacks.remove(utteranceId)?.let { cb -> mainHandler.post { cb() } }
            }
        }.onFailure {
            _isSpeaking.value = false
            completionCallbacks.remove(utteranceId)?.let { cb -> mainHandler.post { cb() } }
        }
    }

    fun stopSpeaking() {
        completionCallbacks.clear()
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun startListening(
        languageMode: LanguageMode,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onNoSpeech: (() -> Unit)? = null,
    ) {
        mainHandler.post {
            hasRetriedWithFallbackLocale = false
            val available = SpeechRecognizer.isRecognitionAvailable(context)
            _speechAvailable.value = available
            if (!available) {
                val msg = "Voice recognition unavailable on this device. You can type below."
                _micError.value = msg
                _isListening.value = false
                onError(msg)
                return@post
            }

            stopSpeaking()
            destroyRecognizerOnMain()

            val primaryLangTag = when (languageMode) {
                LanguageMode.HI -> "hi-IN"
                LanguageMode.EN -> "en-US"
                LanguageMode.AUTO -> "hi-IN"
            }

            val runnable = Runnable {
                startRecognizerSession(
                    langTag = primaryLangTag,
                    onResult = onResult,
                    onError = onError,
                    onNoSpeech = onNoSpeech,
                )
            }
            pendingStartRunnable = runnable
            // Small delay prevents ERROR_RECOGNIZER_BUSY when cycling off TTS or previous session
            mainHandler.postDelayed(runnable, 140L)
        }
    }

    private fun startRecognizerSession(
        langTag: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onNoSpeech: (() -> Unit)?,
    ) {
        val recognizer = runCatching {
            SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        }.getOrElse { ex ->
            Log.e(TAG, "createSpeechRecognizer failed", ex)
            val msg = "Could not open microphone service. Try typing below."
            _micError.value = msg
            _isListening.value = false
            onError(msg)
            return
        }

        speechRecognizer = recognizer
        _micError.value = null
        _isListening.value = true // Show active listening state immediately while recognizer warms up

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                _micError.value = null
                _liveTranscript.value = ""
            }

            override fun onBeginningOfSpeech() {
                _isListening.value = true
            }

            override fun onRmsChanged(rmsdB: Float) {
                _audioLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _audioLevel.value = 0f
            }

            override fun onError(error: Int) {
                Log.w(TAG, "SpeechRecognizer onError code=$error lang=$langTag")
                _isListening.value = false
                _audioLevel.value = 0f

                // Auto-fallback to device default / en-US if Hindi speech pack is missing
                val isLangUnavailable = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                if (isLangUnavailable && !hasRetriedWithFallbackLocale && langTag != "en-US") {
                    hasRetriedWithFallbackLocale = true
                    destroyRecognizerOnMain()
                    mainHandler.postDelayed({
                        startRecognizerSession(
                            langTag = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
                                .let { if (it.startsWith("hi", ignoreCase = true)) "en-US" else it },
                            onResult = onResult,
                            onError = onError,
                            onNoSpeech = onNoSpeech,
                        )
                    }, 180L)
                    return
                }

                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        _micError.value = "Didn't catch that — speak clearly or tap Mic"
                        onNoSpeech?.invoke()
                    }
                    SpeechRecognizer.ERROR_CLIENT -> {
                        // Usually triggered by intentional cancel/restart; do not spam user
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        val msg = "Microphone permission needed — tap Mic to allow"
                        _micError.value = msg
                        onError(msg)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        val msg = "Mic is busy — retrying..."
                        _micError.value = msg
                        onNoSpeech?.invoke()
                    }
                    SpeechRecognizer.ERROR_AUDIO -> {
                        val msg = "Audio input error — check mic or emulator audio"
                        _micError.value = msg
                        onError(msg)
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                        val msg = "Speech network error — check internet or type below"
                        _micError.value = msg
                        onError(msg)
                    }
                    SpeechRecognizer.ERROR_SERVER,
                    SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> {
                        val msg = "Speech service disconnected — tap Mic to retry"
                        _micError.value = msg
                        onError(msg)
                    }
                    else -> {
                        val msg = "Mic stopped (code $error) — tap Mic or type below"
                        _micError.value = msg
                        onError(msg)
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _audioLevel.value = 0f
                val best = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (best.isNotBlank()) {
                    _micError.value = null
                    _liveTranscript.value = best
                    onResult(best)
                } else {
                    _micError.value = "Didn't catch that — speak again"
                    onNoSpeech?.invoke()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _micError.value = null
                    _liveTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }

        runCatching {
            recognizer.startListening(intent)
        }.onFailure { ex ->
            Log.e(TAG, "recognizer.startListening failed", ex)
            _isListening.value = false
            _audioLevel.value = 0f
            val msg = ex.localizedMessage ?: "Failed to start microphone"
            _micError.value = msg
            onError(msg)
        }
    }

    private fun destroyRecognizerOnMain() {
        pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingStartRunnable = null
        val old = speechRecognizer
        speechRecognizer = null
        if (old != null) {
            runCatching {
                old.setRecognitionListener(null)
                old.cancel()
                old.destroy()
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            destroyRecognizerOnMain()
            _isListening.value = false
            _audioLevel.value = 0f
        }
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }

    private fun stripMarkdownForSpeech(raw: String): String =
        raw.replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[*_`#>\\[\\]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
