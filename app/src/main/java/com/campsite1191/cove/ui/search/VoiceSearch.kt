package com.campsite1191.cove.ui.search

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.campsite1191.cove.util.MicPermission
import com.campsite1191.cove.util.helpers.PermissionHelpers

enum class VoiceError {
    NO_MATCH,
    TIMEOUT,
    NETWORK,
    AUDIO,
    PERMISSION,
    UNAVAILABLE,
    BUSY
}

@androidx.compose.runtime.Immutable
sealed interface VoiceState {
    data object Idle : VoiceState
    data object Starting : VoiceState
    data object Ready : VoiceState
    data object Speaking : VoiceState
    data object Processing : VoiceState
    data class Error(val error: VoiceError) : VoiceState
}

internal fun normalizeRmsDb(rmsdB: Float): Float = ((rmsdB - RMS_MIN_DB) / (RMS_MAX_DB - RMS_MIN_DB)).coerceIn(0f, 1f)

internal fun mapSpeechError(error: Int): VoiceError = when (error) {
    SpeechRecognizer.ERROR_NO_MATCH -> VoiceError.NO_MATCH
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceError.TIMEOUT
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceError.NETWORK
    SpeechRecognizer.ERROR_AUDIO -> VoiceError.AUDIO
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceError.PERMISSION
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> VoiceError.BUSY
    else -> VoiceError.UNAVAILABLE
}

private const val RMS_MIN_DB = -2f
private const val RMS_MAX_DB = 10f

/**
 * Voice search powered by Android's built-in [SpeechRecognizer] (with API 31+ on-device fallback).
 * Emits lifecycle states, normalized RMS audio levels, partial transcripts, and typed errors.
 */
class VoiceSearch(
    private val context: Context,
    private val callback: Callback
) {
    interface Callback {
        fun onListening(listening: Boolean)
        fun onPartialResult(text: String)
        fun onResult(text: String)
        fun onUnavailable()
        fun onStateChanged(state: VoiceState) {}
        fun onRmsChanged(level: Float) {}
        fun onError(error: VoiceError) {}
    }

    private var recognizer: SpeechRecognizer? = null
    var isListening: Boolean = false
        private set

    fun start() {
        stop()

        if (!PermissionHelpers.hasMicPermissions(context)) {
            MicPermission.run(context) { start() }
            return
        }

        val speechRecognizer = createRecognizer(context)
        if (speechRecognizer == null) {
            emitError(VoiceError.UNAVAILABLE)
            callback.onUnavailable()
            return
        }

        recognizer = speechRecognizer
        isListening = true
        callback.onListening(true)
        callback.onStateChanged(VoiceState.Starting)

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                callback.onStateChanged(VoiceState.Ready)
            }

            override fun onBeginningOfSpeech() {
                callback.onStateChanged(VoiceState.Speaking)
            }

            override fun onRmsChanged(rmsdB: Float) {
                callback.onRmsChanged(normalizeRmsDb(rmsdB))
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                callback.onRmsChanged(0f)
                callback.onStateChanged(VoiceState.Processing)
            }

            override fun onError(error: Int) {
                Log.e(TAG, "Recognizer error: $error")
                val mapped = mapSpeechError(error)
                stopInternal(notifyIdle = false)
                emitError(mapped)
                if (mapped == VoiceError.PERMISSION || mapped == VoiceError.UNAVAILABLE) {
                    callback.onUnavailable()
                }
            }

            override fun onResults(results: Bundle?) {
                val text = first(results)
                stop()
                if (!text.isNullOrBlank()) {
                    callback.onResult(text)
                } else {
                    emitError(VoiceError.NO_MATCH)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                first(partialResults)?.let(callback::onPartialResult)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        try {
            speechRecognizer.startListening(createIntent(context))
        } catch (e: SecurityException) {
            Log.e(TAG, "SpeechRecognizer start failed: ${e.message}")
            stopInternal(notifyIdle = false)
            emitError(VoiceError.PERMISSION)
            callback.onUnavailable()
        } catch (e: IllegalStateException) {
            Log.e(TAG, "SpeechRecognizer start failed: ${e.message}")
            stopInternal(notifyIdle = false)
            emitError(VoiceError.UNAVAILABLE)
            callback.onUnavailable()
        }
    }

    fun stop() {
        stopInternal(notifyIdle = true)
    }

    private fun stopInternal(notifyIdle: Boolean) {
        val current = recognizer
        recognizer = null
        if (current != null) {
            try {
                current.cancel()
            } catch (_: IllegalStateException) {
            }
            try {
                current.destroy()
            } catch (_: IllegalStateException) {
            }
        }
        if (isListening) {
            isListening = false
            callback.onListening(false)
        }
        callback.onRmsChanged(0f)
        if (notifyIdle) {
            callback.onStateChanged(VoiceState.Idle)
        }
    }

    private fun emitError(error: VoiceError) {
        callback.onStateChanged(VoiceState.Error(error))
        callback.onError(error)
    }

    companion object {
        private const val TAG = "VoiceSearch"
        private const val MAX_RESULTS = 5

        private fun createRecognizer(context: Context): SpeechRecognizer? = when {
            SpeechRecognizer.isRecognitionAvailable(context) ->
                SpeechRecognizer.createSpeechRecognizer(context)

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context) ->
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)

            else -> null
        }

        private fun createIntent(context: Context): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_RESULTS)
        }

        private fun first(results: Bundle?): String? {
            val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            return texts?.firstOrNull()
        }
    }
}
