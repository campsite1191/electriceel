package com.campsite1191.cove.ui.modern.search

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.campsite1191.cove.util.helpers.PermissionHelpers
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.SearchDataEntryPoint
import com.campsite1191.cove.util.MicPermission
import net.gotev.speech.GoogleVoiceTypingDisabledException
import net.gotev.speech.Speech
import net.gotev.speech.SpeechDelegate
import net.gotev.speech.SpeechRecognitionNotAvailable

/**
 * Voice search with the recognizer chosen in the search settings: system (in-app) or the Gotev library.
 * Unclearly unavailable cases fall back to the keyboard.
 */
class ModernVoiceSearch(
    private val context: Context,
    private val callback: Callback,
) {
    interface Callback {
        fun onListening(listening: Boolean)
        fun onPartialResult(text: String)
        fun onResult(text: String)
        fun onUnavailable()
    }

    private var recognizer: SpeechRecognizer? = null
    private var isGotevActive = false

    fun start() {
        stop()

        when (SearchDataEntryPoint.from(context).speechRecognizerType) {
            SearchData.SPEECH_RECOGNIZER_SYSTEM -> startSystem()
            SearchData.SPEECH_RECOGNIZER_GOTEV -> startGotev()
            else -> callback.onUnavailable()
        }
    }

    fun stop() {
        recognizer?.destroy()
        recognizer = null

        if (isGotevActive) {
            isGotevActive = false
            try {
                Speech.getInstance().stopListening()
            } catch (e: IllegalArgumentException) {
                Log.e(TAG, "Gotev stop error: ${e.message}")
            } catch (e: NoSuchMethodError) {
                Log.e(TAG, "Gotev stop error: ${e.message}")
            }
        }

        callback.onListening(false)
    }

    private fun startSystem() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            callback.onUnavailable()
            return
        }

        if (!PermissionHelpers.hasMicPermissions(context)) {
            MicPermission.run(context) { startSystem() }
            return
        }

        val speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = speechRecognizer
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                callback.onListening(true)
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                Log.e(TAG, "Recognizer error: $error")
                stop()

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    callback.onUnavailable()
                }
            }

            override fun onResults(results: Bundle?) {
                val text = first(results)
                stop()

                if (text != null) {
                    callback.onResult(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                first(partialResults)?.let(callback::onPartialResult)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        speechRecognizer.startListening(
            createIntent().apply { putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true) },
        )
    }

    private fun startGotev() {
        if (!PermissionHelpers.hasMicPermissions(context)) {
            MicPermission.run(context) { startGotev() }
            return
        }

        try {
            Speech.init(context)
            isGotevActive = true
            Speech.getInstance().startListening(object : SpeechDelegate {
                override fun onStartOfSpeech() {
                    callback.onListening(true)
                }

                override fun onSpeechRmsChanged(value: Float) = Unit

                override fun onSpeechPartialResults(results: List<String>) {
                    callback.onPartialResult(results.joinToString(" ").trim())
                }

                override fun onSpeechResult(result: String) {
                    isGotevActive = false
                    callback.onListening(false)
                    callback.onResult(result)
                }
            })
        } catch (e: SpeechRecognitionNotAvailable) {
            Log.e(TAG, "Gotev recognizer not available: ${e.message}")
            isGotevActive = false
            callback.onUnavailable()
        } catch (e: GoogleVoiceTypingDisabledException) {
            Log.e(TAG, "Gotev recognizer not available: ${e.message}")
            isGotevActive = false
            callback.onUnavailable()
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Gotev recognizer not available: ${e.message}")
            isGotevActive = false
            callback.onUnavailable()
        }
    }

    companion object {
        private const val TAG = "ModernVoiceSearch"

        private fun createIntent(): Intent {
            return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            }
        }

        private fun first(results: Bundle?): String? {
            val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            return texts?.firstOrNull()
        }
    }
}
