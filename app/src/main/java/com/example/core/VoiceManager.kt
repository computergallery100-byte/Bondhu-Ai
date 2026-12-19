package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

sealed interface SpeechInputState {
    data object Idle : SpeechInputState
    data object Listening : SpeechInputState
    data class Partial(val text: String) : SpeechInputState
    data class Result(val text: String) : SpeechInputState
    data class Error(val message: String) : SpeechInputState
}

enum class TtsPlaybackState { IDLE, SPEAKING, PAUSED }

class VoiceManager(private val context: Context) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastUtteranceText: String = ""
    private var lastUtteranceLocale: String = "bn-BD"
    private var lastSpokenCharIndex: Int = 0

    private val _speechState = MutableStateFlow<SpeechInputState>(SpeechInputState.Idle)
    val speechState: StateFlow<SpeechInputState> = _speechState.asStateFlow()

    private val _ttsState = MutableStateFlow(TtsPlaybackState.IDLE)
    val ttsState: StateFlow<TtsPlaybackState> = _ttsState.asStateFlow()

    private val _ttsNotice = MutableStateFlow<String?>(null)
    val ttsNotice: StateFlow<String?> = _ttsNotice.asStateFlow()

    private val _rmsDb = MutableStateFlow(0f)
    val rmsDb: StateFlow<Float> = _rmsDb.asStateFlow()

    private fun ensureTts(onReady: (() -> Unit)? = null) {
        if (ttsReady && tts != null) {
            onReady?.invoke()
            return
        }
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _ttsState.value = TtsPlaybackState.SPEAKING
                        }

                        override fun onRangeStart(
                            utteranceId: String?,
                            start: Int,
                            end: Int,
                            frame: Int
                        ) {
                            lastSpokenCharIndex = start
                        }

                        override fun onDone(utteranceId: String?) {
                            if (_ttsState.value != TtsPlaybackState.PAUSED) {
                                _ttsState.value = TtsPlaybackState.IDLE
                                lastSpokenCharIndex = 0
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _ttsState.value = TtsPlaybackState.IDLE
                        }
                    })
                    onReady?.invoke()
                } else {
                    _ttsNotice.value = "Text-to-Speech engine could not be initialized on this device."
                }
            }
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening(localeTag: String) {
        if (!isSpeechRecognitionAvailable()) {
            _speechState.value = SpeechInputState.Error(
                "Speech recognition service is not available on this device."
            )
            return
        }
        stopListening()
        _speechState.value = SpeechInputState.Listening

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _speechState.value = SpeechInputState.Listening
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                _rmsDb.value = rmsdB.coerceIn(0f, 12f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _rmsDb.value = 0f
            }

            override fun onError(error: Int) {
                _rmsDb.value = 0f
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
                    SpeechRecognizer.ERROR_CLIENT -> "Speech recognition cancelled."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network error during voice recognition. Check your internet connection."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Could not understand speech. Please speak clearly and try again."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice service is busy. Please try again shortly."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the microphone to speak."
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "Requested voice language ($localeTag) is unavailable on this device. Switching to device default may help."
                    else -> "Voice recognition failed (code $error). Please try again."
                }
                _speechState.value = SpeechInputState.Error(message)
            }

            override fun onResults(results: Bundle?) {
                _rmsDb.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull().orEmpty().trim()
                if (best.isNotEmpty()) {
                    _speechState.value = SpeechInputState.Result(best)
                } else {
                    _speechState.value = SpeechInputState.Error("No text recognized. Please try again.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull().orEmpty().trim()
                if (best.isNotEmpty()) {
                    _speechState.value = SpeechInputState.Partial(best)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _speechState.value = SpeechInputState.Error(
                e.localizedMessage ?: "Failed to start voice recognition."
            )
        }
    }

    fun stopListening() {
        _rmsDb.value = 0f
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
        if (_speechState.value is SpeechInputState.Listening) {
            _speechState.value = SpeechInputState.Idle
        }
    }

    fun clearSpeechState() {
        _speechState.value = SpeechInputState.Idle
    }

    fun speak(text: String, localeTag: String = "bn-BD", speechRate: Float = 1.0f) {
        val clean = sanitizeForSpeech(text)
        if (clean.isBlank()) return
        lastUtteranceText = clean
        lastUtteranceLocale = localeTag
        lastSpokenCharIndex = 0
        _ttsNotice.value = null

        ensureTts {
            val engine = tts ?: return@ensureTts
            val desiredLocale = Locale.forLanguageTag(localeTag)
            val availability = engine.isLanguageAvailable(desiredLocale)
            if (availability == TextToSpeech.LANG_MISSING_DATA ||
                availability == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                val fallback = Locale.US
                engine.language = fallback
                _ttsNotice.value = if (localeTag == "bn-BD") {
                    "Bengali TTS voice pack is not installed on this device; using fallback English voice."
                } else {
                    "Selected voice locale is unavailable; using fallback voice."
                }
            } else {
                engine.language = desiredLocale
            }
            engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.6f))
            val id = "bondhu_${UUID.randomUUID()}"
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, id)
            _ttsState.value = TtsPlaybackState.SPEAKING
        }
    }

    fun pauseSpeech() {
        if (_ttsState.value == TtsPlaybackState.SPEAKING) {
            _ttsState.value = TtsPlaybackState.PAUSED
            tts?.stop()
        }
    }

    fun resumeSpeech(speechRate: Float = 1.0f) {
        if (_ttsState.value == TtsPlaybackState.PAUSED && lastUtteranceText.isNotBlank()) {
            val remaining = lastUtteranceText.drop(lastSpokenCharIndex.coerceIn(0, lastUtteranceText.length))
            if (remaining.isNotBlank()) {
                speak(remaining, lastUtteranceLocale, speechRate)
            } else {
                _ttsState.value = TtsPlaybackState.IDLE
            }
        }
    }

    fun stopSpeech() {
        lastSpokenCharIndex = 0
        _ttsState.value = TtsPlaybackState.IDLE
        tts?.stop()
    }

    fun clearNotice() {
        _ttsNotice.value = null
    }

    fun release() {
        stopListening()
        stopSpeech()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted ")
            .replace(Regex("[*_#`>~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3500)
    }
}
