package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class LiveSpeechState(
    val isAvailable: Boolean = false,
    val isListening: Boolean = false,
    val partialText: String = "",
    val finalText: String = "",
    val confidence: Float? = null,
    val isUncertain: Boolean = false,
    val rmsDb: Float = 0f,
    val errorMessage: String? = null
)

/**
 * Manages Android on-device SpeechRecognizer cleanly on the Main thread.
 * Reports exact availability and never simulates speech recognition results.
 */
class LiveSpeechRecognizerManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(
        LiveSpeechState(isAvailable = checkAvailable())
    )
    val state: StateFlow<LiveSpeechState> = _state.asStateFlow()

    fun checkAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun startListening(languageCode: String, onFinalText: (String, Float?, Boolean) -> Unit = { _, _, _ -> }) {
        mainHandler.post {
            val available = checkAvailable()
            if (!available) {
                _state.value = _state.value.copy(
                    isAvailable = false,
                    isListening = false,
                    errorMessage = "Live on-device SpeechRecognizer service is unavailable on this device. Record audio to transcribe via backend Whisper STT instead."
                )
                return@post
            }

            destroyInternal()
            val instance = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            if (instance == null) {
                _state.value = _state.value.copy(
                    isAvailable = false,
                    isListening = false,
                    errorMessage = "Could not initialize Android SpeechRecognizer."
                )
                return@post
            }

            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(
                        isAvailable = true,
                        isListening = true,
                        partialText = "",
                        errorMessage = null
                    )
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    _state.value = _state.value.copy(rmsDb = rmsdB)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false)
                }

                override fun onError(error: Int) {
                    val msg = mapRecognizerError(error)
                    _state.value = _state.value.copy(
                        isListening = false,
                        errorMessage = msg
                    )
                }

                override fun onResults(results: Bundle?) {
                    val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                    val bestText = texts?.firstOrNull()?.trim().orEmpty()
                    val bestScore = scores?.firstOrNull()?.takeIf { it >= 0f }
                    val uncertain = bestText.isBlank() || (bestScore != null && bestScore < 0.55f)
                    _state.value = _state.value.copy(
                        isListening = false,
                        partialText = "",
                        finalText = bestText,
                        confidence = bestScore,
                        isUncertain = uncertain,
                        errorMessage = if (bestText.isBlank()) "No intelligible speech recognized. Try again or type manually." else null
                    )
                    if (bestText.isNotBlank()) {
                        onFinalText(bestText, bestScore, uncertain)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.value = _state.value.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            recognizer = instance
            val tag = if (languageCode == "auto") Locale.getDefault().toLanguageTag() else Locale.forLanguageTag(languageCode).toLanguageTag()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            runCatching {
                instance.startListening(intent)
                _state.value = _state.value.copy(isAvailable = true, isListening = true, errorMessage = null)
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isListening = false,
                    errorMessage = err.localizedMessage ?: "Failed to start live speech recognition."
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            _state.value = _state.value.copy(isListening = false)
        }
    }

    fun cancelListening() {
        mainHandler.post {
            runCatching { recognizer?.cancel() }
            _state.value = _state.value.copy(isListening = false, partialText = "")
        }
    }

    fun destroy() {
        mainHandler.post { destroyInternal() }
    }

    private fun destroyInternal() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        _state.value = _state.value.copy(isListening = false)
    }

    private fun mapRecognizerError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio capture failed."
        SpeechRecognizer.ERROR_CLIENT -> "Speech recognizer was interrupted."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for speech recognition."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network error interrupted speech recognition."
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech could be matched confidently. Please try speaking more clearly."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Stop active capture and retry."
        SpeechRecognizer.ERROR_SERVER -> "Device speech recognition server returned an error."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected before timeout."
        else -> "Speech recognition failed (code $code)."
    }
}
