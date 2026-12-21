package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.audio.TeeAudioProcessor

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * How long the decoded sound has been silent (see PlaybackHealth): a copy of the PCM the player outputs, the output itself isn't
 * changed. Encoded sound sent as it is (passthrough) isn't seen: it reads as not silent.
 */
class SilenceDetector private constructor() : TeeAudioProcessor.AudioBufferSink {
    @Volatile
    private var mSampleRateHz = 0

    @Volatile
    private var mChannelCount = 0

    @Volatile
    private var mEncoding = C.ENCODING_INVALID

    @Volatile
    private var mSilentFrames = 0L

    /**
     * Of PCM with sound in it, since the app started: unlike the silence's length, a flush (a seek, a new format) doesn't change it
     */
    @Volatile
    private var mSoundBuffers = 0L

    /**
     * On the playback thread: a new format, a seek
     */
    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        mSampleRateHz = sampleRateHz
        mChannelCount = channelCount
        mEncoding = encoding
        mSilentFrames = 0
    }

    /**
     * On the playback thread: read only
     */
    override fun handleBuffer(buffer: ByteBuffer) {
        val channelCount = mChannelCount

        if (channelCount <= 0) {
            return
        }

        val data = buffer.order(ByteOrder.nativeOrder())
        val isSilent: Boolean
        val frames: Int

        if (mEncoding == C.ENCODING_PCM_16BIT) {
            isSilent = isSilent16Bit(data)
            frames = data.remaining() / (2 * channelCount)
        } else if (mEncoding == C.ENCODING_PCM_FLOAT) {
            isSilent = isSilentFloat(data)
            frames = data.remaining() / (4 * channelCount)
        } else {
            // Not looked at: never silent
            mSilentFrames = 0
            return
        }

        if (isSilent) {
            mSilentFrames += frames
        } else {
            mSilentFrames = 0
            mSoundBuffers++
        }
    }

    companion object {
        private val sInstance = SilenceDetector()

        /**
         * Digital silence, with dither: ±2 of 16 bits
         */
        private const val MAX_SILENT_16BIT = 2
        private val MAX_SILENT_FLOAT = 2f / Short.MAX_VALUE

        /**
         * For the player's audio processors (see TvRenderersFactory#buildAudioProcessors)
         */
        @JvmStatic
        fun createProcessor(): AudioProcessor {
            return TeeAudioProcessor(sInstance)
        }

        /**
         * Silent this long, up to the last sound decoded. 0 when the sound isn't PCM.
         */
        @JvmStatic
        fun getSilentMs(): Long {
            val sampleRateHz = sInstance.mSampleRateHz

            return if (sampleRateHz > 0) sInstance.mSilentFrames * 1_000 / sampleRateHz else 0L
        }

        /**
         * The decoded buffers that had sound in them so far: more than before, a sound was decoded since
         */
        @JvmStatic
        fun getSoundBuffers(): Long {
            return sInstance.mSoundBuffers
        }

        private fun isSilent16Bit(data: ByteBuffer): Boolean {
            var i = data.position()

            while (i + 1 < data.limit()) {
                val sample = data.getShort(i).toInt()

                if (sample > MAX_SILENT_16BIT || sample < -MAX_SILENT_16BIT) {
                    return false
                }

                i += 2
            }

            return true
        }

        private fun isSilentFloat(data: ByteBuffer): Boolean {
            var i = data.position()

            while (i + 3 < data.limit()) {
                val sample = data.getFloat(i)

                if (sample > MAX_SILENT_FLOAT || sample < -MAX_SILENT_FLOAT) {
                    return false
                }

                i += 4
            }

            return true
        }
    }
}
