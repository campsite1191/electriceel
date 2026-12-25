package com.campsite1191.cove.ui.search

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceSearchTest {
    @Test
    fun normalizeRmsDbClampsToUnitRange() {
        assertEquals(0f, normalizeRmsDb(-5f), 0.001f)
        assertEquals(0f, normalizeRmsDb(-2f), 0.001f)
        assertEquals(0.5f, normalizeRmsDb(4f), 0.001f)
        assertEquals(1f, normalizeRmsDb(10f), 0.001f)
        assertEquals(1f, normalizeRmsDb(18f), 0.001f)
    }

    @Test
    fun mapSpeechErrorMapsFrameworkCodes() {
        assertEquals(VoiceError.NO_MATCH, mapSpeechError(SpeechRecognizer.ERROR_NO_MATCH))
        assertEquals(VoiceError.TIMEOUT, mapSpeechError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertEquals(VoiceError.NETWORK, mapSpeechError(SpeechRecognizer.ERROR_NETWORK))
        assertEquals(VoiceError.NETWORK, mapSpeechError(SpeechRecognizer.ERROR_NETWORK_TIMEOUT))
        assertEquals(VoiceError.AUDIO, mapSpeechError(SpeechRecognizer.ERROR_AUDIO))
        assertEquals(VoiceError.PERMISSION, mapSpeechError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertEquals(VoiceError.BUSY, mapSpeechError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
        assertEquals(VoiceError.UNAVAILABLE, mapSpeechError(SpeechRecognizer.ERROR_CLIENT))
    }
}
