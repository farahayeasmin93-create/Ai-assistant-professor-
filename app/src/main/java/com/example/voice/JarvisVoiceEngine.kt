package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.data.AssistantLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "JarvisVoiceEngine"

class JarvisVoiceEngine(
    private val context: Context,
    private val onWakeWordTriggered: () -> Unit,
    private val onFinalCommand: (String) -> Unit,
    private val onVoiceError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var wakeModeActive = false
    private var activeCommandListening = false
    private var pausedForSpeech = false
    private var currentLanguage = AssistantLanguage.ENGLISH

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isWakeListening = MutableStateFlow(false)
    val isWakeListening: StateFlow<Boolean> = _isWakeListening.asStateFlow()

    private val wakePhrases = listOf(
        "hey jarvis",
        "ok jarvis",
        "hi jarvis",
        "jarvis",
        "हे जार्विस",
        "जार्विस"
    )

    fun isRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context.applicationContext)

    fun startActiveCommandListening(language: AssistantLanguage) {
        currentLanguage = language
        activeCommandListening = true
        pausedForSpeech = false
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            beginRecognitionSession(language, isWakeSession = false)
        }
    }

    fun setWakeWordMode(enabled: Boolean, language: AssistantLanguage) {
        currentLanguage = language
        wakeModeActive = enabled
        mainHandler.removeCallbacksAndMessages(null)
        if (enabled) {
            if (!activeCommandListening && !pausedForSpeech) {
                mainHandler.post {
                    beginRecognitionSession(language, isWakeSession = true)
                }
            }
        } else {
            _isWakeListening.value = false
            if (!activeCommandListening) {
                stopListeningInternal()
            }
        }
    }

    fun pauseForTts() {
        pausedForSpeech = true
        mainHandler.removeCallbacksAndMessages(null)
        stopListeningInternal()
    }

    fun resumeAfterTts(language: AssistantLanguage) {
        pausedForSpeech = false
        currentLanguage = language
        if (wakeModeActive && !activeCommandListening) {
            scheduleWakeRestart(delayMs = 450L)
        }
    }

    fun stopAll() {
        wakeModeActive = false
        activeCommandListening = false
        pausedForSpeech = false
        mainHandler.removeCallbacksAndMessages(null)
        stopListeningInternal()
    }

    fun destroy() {
        stopAll()
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
    }

    private fun stopListeningInternal() {
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _isWakeListening.value = false
            _audioLevel.value = 0f
            _partialTranscript.value = ""
        }
    }

    private fun beginRecognitionSession(language: AssistantLanguage, isWakeSession: Boolean) {
        if (!isRecognitionAvailable()) {
            _isListening.value = false
            _isWakeListening.value = false
            if (!isWakeSession) {
                onVoiceError("Speech recognition service is unavailable on this device.")
            }
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(createListener(isWakeSession))
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            }

            _partialTranscript.value = ""
            _isListening.value = !isWakeSession
            _isWakeListening.value = isWakeSession
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _isListening.value = false
            _isWakeListening.value = false
            if (!isWakeSession) {
                onVoiceError("Could not start microphone listener: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    private fun createListener(isWakeSession: Boolean): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (isWakeSession) {
                    _isWakeListening.value = true
                } else {
                    _isListening.value = true
                }
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _audioLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _audioLevel.value = 0f
            }

            override fun onError(error: Int) {
                _audioLevel.value = 0f
                _isListening.value = false
                _isWakeListening.value = false

                if (isWakeSession) {
                    if (wakeModeActive && !pausedForSpeech && !activeCommandListening) {
                        val backoffMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200L else 650L
                        scheduleWakeRestart(backoffMs)
                    }
                    return
                }

                activeCommandListening = false
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Tap the mic and try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap the mic to speak."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Voice recognition network issue. Please check connectivity."
                    else -> "Voice listener stopped (code $error)."
                }
                onVoiceError(msg)
                if (wakeModeActive && !pausedForSpeech) {
                    scheduleWakeRestart(700L)
                }
            }

            override fun onResults(results: Bundle?) {
                _audioLevel.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull()?.trim().orEmpty()
                _partialTranscript.value = ""

                if (isWakeSession) {
                    _isWakeListening.value = false
                    handleWakeTranscript(transcript)
                } else {
                    _isListening.value = false
                    activeCommandListening = false
                    if (transcript.isNotBlank()) {
                        onFinalCommand(stripLeadingWakePhrase(transcript))
                    } else if (wakeModeActive && !pausedForSpeech) {
                        scheduleWakeRestart(600L)
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches =
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotBlank()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    private fun handleWakeTranscript(transcript: String) {
        val lower = transcript.lowercase()
        val matchedPhrase = wakePhrases.firstOrNull { lower.contains(it) }
        if (matchedPhrase != null) {
            val remainder = stripLeadingWakePhrase(transcript)
            onWakeWordTriggered()
            if (remainder.length >= 2) {
                onFinalCommand(remainder)
            } else {
                startActiveCommandListening(currentLanguage)
            }
        } else if (wakeModeActive && !pausedForSpeech && !activeCommandListening) {
            scheduleWakeRestart(400L)
        }
    }

    private fun stripLeadingWakePhrase(input: String): String {
        var result = input.trim()
        for (phrase in wakePhrases) {
            val idx = result.lowercase().indexOf(phrase)
            if (idx >= 0) {
                result = result.substring(idx + phrase.length).trim(' ', ',', '.', ':', '!', '?')
                break
            }
        }
        return result
    }

    private fun scheduleWakeRestart(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (wakeModeActive && !activeCommandListening && !pausedForSpeech) {
                beginRecognitionSession(currentLanguage, isWakeSession = true)
            }
        }, delayMs)
    }
}
