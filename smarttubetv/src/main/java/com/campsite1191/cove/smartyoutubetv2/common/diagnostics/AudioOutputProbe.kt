package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import java.util.ArrayList
import java.util.HashSet
import java.util.LinkedHashMap
import java.util.Locale
import java.util.regex.Pattern

/**
 * What a refused AudioTrack leaves to tell (see ErrorFixerController): the platform's reason for it in the app's own log, whether the
 * device takes a new track of 44.1 kHz and of 48 kHz now, of the player's config, low-latency or float, whether its output is broken (it
 * gives no buffer size for them), how many players every app has, and how long ago an output came or went (e.g. the TV or the receiver
 * switched off and on). A Shield refused every 44.1 kHz track, a new process's first one too, till the device was restarted (FARAJV5R
 * #40–#41, 9M6NBWN7): the app held none, and nothing told why, whether a 48 kHz one (Opus) or one on another output would have
 * played, whether another app filled the mixer, or what it started with.
 */
class AudioOutputProbe private constructor() {
    /**
     * The app's own log lines since a time (wall clock), as logcat -v brief writes them
     */
    internal fun interface LogSource {
        @Throws(IOException::class)
        fun read(sinceWallMs: Long): List<String>
    }

    companion object {
        /**
         * AAC's and Opus's, as YouTube serves them
         */
        private val SAMPLE_RATES = intArrayOf(44_100, 48_000)
        /**
         * The player's refusal is in the log this long before it's told: DefaultAudioSink retries for 200 ms (see AudioTrackInitRetry)
         */
        private const val LOG_WINDOW_MS = 3_000L
        /**
         * logcat -d exits once it has written what it has. Killed past this: the main thread waits on it.
         */
        private const val LOG_TIMEOUT_MS = 2_000L
        private const val MAX_LOG_READ_LINES = 2_000
        private const val MAX_LOG_LINES = 12
        private const val MAX_LOG_LINE_CHARS = 300
        /**
         * logcat -v brief: "E/AudioTrack( 1234): createTrack_l(0): AudioFlinger could not create track, status: -12 output 13"
         */
        private val BRIEF_LINE = Pattern.compile("^([VDIWEFA])/(.+?)\\(\\s*\\d+\\): (.*)$")
        /**
         * The native status of a refused track (status_t, e.g. -12 NO_MEMORY, -19 NO_INIT), most telling first: the JNI's line (what the
         * track's setup returned), AudioTrack's own (AudioFlinger's answer: "status: 0 output 0" when it gave no output, which the setup
         * returns as NO_INIT), any line of an audio tag. A failure only: negative. Not the Java one's "Error code -20" (it's the JNI's setup
         * failing, always).
         */
        private val STATUS_PATTERNS = arrayOf(
            Pattern.compile("Error (-\\d+) initializing AudioTrack"),
            Pattern.compile("could not create track, status:? (-\\d+)"),
            Pattern.compile("status:? (-\\d+)")
        )
        /**
         * DefaultAudioSink's, under the platform's tag: what the player did, not the platform's reason
         */
        private const val OWN_RETRY_LINE = "Retrying AudioTrack creation"
        /**
         * The outputs there are, by ID (see AudioDeviceInfo#getId): one added or removed is a change
         */
        private val sOutputIds: MutableSet<Int> = HashSet()
        /**
         * When the outputs began to be watched, and when they last changed (elapsed realtime), -1 for not yet
         */
        private var sWatchedSinceMs = -1L
        private var sChangedMs = -1L
        @VisibleForTesting
        @JvmField
        internal
        var sLogSource: LogSource = LogSource { sinceWallMs -> readOwnLog(sinceWallMs) }
        /**
         * When the last probe ended (wall clock), 0 for none: its own tracks' lines are before it
         */
        @Volatile
        private var sLastProbeEndMs = 0L

        /**
         * The outputs are watched from now on, for when one last came or went. Once a process.
         */
        @JvmStatic
        @Synchronized
        fun init(context: Context?) {
            if (sWatchedSinceMs >= 0 || context == null) {
                return
            }

            val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager?

            if (audioManager == null) {
                return
            }

            try {
                for (device in audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                    sOutputIds.add(device.id)
                }

                // Told the outputs there are at once: no change, they're known
                audioManager.registerAudioDeviceCallback(object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                        onOutputs(addedDevices, true)
                    }

                    override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                        onOutputs(removedDevices, false)
                    }
                }, Handler(Looper.getMainLooper()))
                sWatchedSinceMs = SystemClock.elapsedRealtime()
            } catch (e: RuntimeException) {
                // Diagnostics only: unwatched, the changes are unknown
                android.util.Log.e("AudioOutputProbe", "Can't watch the audio outputs: " + e)
            }
        }

        /**
         * How long ago an output last came or went (e.g. the TV's HDMI sink, off and on), -1 for none since they were watched (see #init)
         */
        @JvmStatic
        @Synchronized
        fun getOutputChangeMsAgo(): Long {
            return if (sChangedMs >= 0) SystemClock.elapsedRealtime() - sChangedMs else -1L
        }

        @Synchronized
        private fun onOutputs(@Nullable devices: Array<AudioDeviceInfo>?, isAdded: Boolean) {
            if (devices == null) {
                return
            }

            var isChanged = false

            for (device in devices) {
                if (!device.isSink) {
                    continue
                }

                // Both sides always: the set changes even when a change was seen already
                val changed = if (isAdded) sOutputIds.add(device.id) else sOutputIds.remove(device.id)
                isChanged = isChanged or changed
            }

            if (isChanged) {
                sChangedMs = SystemClock.elapsedRealtime()
            }
        }

        /**
         * Now, of the player's refused track of the rate, channel mask and buffer size given (0 or less for unknown): e.g. {"nativeStatus":
         * -12, "log": ["E/AudioTrack: createTrack_l(0): AudioFlinger could not create track, status: -12 output 13 (x10)", …],
         * "minBuffer44100": 7056, "track44100": "refused", "minBuffer48000": 7680, "track48000": "ok", "trackAsPlayer": "refused",
         * "trackLowLatency": "ok", "trackFloat": "refused", "players": 3, "outputChangeMsAgo": 5200, "outputsWatchedMs": 123000}.
         * <ul>
         *     <li>nativeStatus and log: what the platform logged in the app's process of the player's refusal, before the probe's own
         *     tracks; nativeStatus null when no line had one, logError when the log couldn't be read</li>
         *     <li>a track is "ok", "refused", or the class of what its making threw</li>
         *     <li>trackAsPlayer: the player's exact config, 16-bit; trackLowLatency (Android 8+): its rate and channels on the device's
         *     low-latency output, 16-bit; trackFloat: its rate and channels as float. 44.1 kHz stereo when the player's isn't known, and no
         *     trackAsPlayer.</li>
         *     <li>the players are every app's (Android 8+)</li>
         *     <li>the change is null with none since the outputs were watched</li>
         * </ul>
         * A part that can't be read is {"error": "…"}, the rest is still there.
         */
        @JvmStatic
        fun probe(@Nullable context: Context?, sampleRate: Int, channelMask: Int, bufferBytes: Int): JSONObject {
            val result = JSONObject()

            try {
                // First: the probe's own tracks may be refused too, and log the same. Nor the probe's before: refusals 2.9 s apart
                // (9M6NBWN7 #1–#2) have the first one's probe in the second one's window.
                val sinceMs = System.currentTimeMillis() - LOG_WINDOW_MS
                val lastProbeEndMs = sLastProbeEndMs
                // Past now: the clock was set back since, and the time says nothing
                putLog(result, if (lastProbeEndMs > sinceMs && lastProbeEndMs <= sinceMs + LOG_WINDOW_MS) lastProbeEndMs else sinceMs)

                for (rate in SAMPLE_RATES) {
                    val minBufferBytes = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
                    // Negative: the device's output can't say (an error)
                    result.put("minBuffer" + rate, minBufferBytes)
                    // 250 ms of 2 channels of 2 bytes, as the player makes it, or the device's least if that's more (see DefaultAudioSink)
                    result.put("track" + rate, tryTrack(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(minBufferBytes, rate), false))
                }

                val isPlayerKnown = sampleRate > 0 && channelMask > 0 && bufferBytes > 0
                val rate = if (isPlayerKnown) sampleRate else 44_100
                val channels = if (isPlayerKnown) channelMask else AudioFormat.CHANNEL_OUT_STEREO

                if (isPlayerKnown) {
                    result.put("trackAsPlayer", tryTrack(rate, channels, AudioFormat.ENCODING_PCM_16BIT, bufferBytes, false))
                }

                if (Build.VERSION.SDK_INT >= 26) {
                    // Another output than the player's: its own mixer
                    result.put("trackLowLatency", tryTrack(rate, channels, AudioFormat.ENCODING_PCM_16BIT,
                        AudioTrack.getMinBufferSize(rate, channels, AudioFormat.ENCODING_PCM_16BIT), true))
                }

                result.put("trackFloat", tryTrack(rate, channels, AudioFormat.ENCODING_PCM_FLOAT,
                    AudioTrack.getMinBufferSize(rate, channels, AudioFormat.ENCODING_PCM_FLOAT), false))

                val audioManager = context?.getSystemService(Context.AUDIO_SERVICE) as AudioManager?

                if (Build.VERSION.SDK_INT >= 26 && audioManager != null) {
                    result.put("players", audioManager.activePlaybackConfigurations.size)
                }

                // The @Synchronized methods' lock: the companion's, as theirs is
                synchronized(this) {
                    val nowMs = SystemClock.elapsedRealtime()
                    result.put("outputChangeMsAgo", if (sChangedMs >= 0) nowMs - sChangedMs else JSONObject.NULL)
                    result.put("outputsWatchedMs", if (sWatchedSinceMs >= 0) nowMs - sWatchedSinceMs else JSONObject.NULL)
                }
            } catch (e: Exception) {
                try {
                    result.put("error", e.javaClass.simpleName + ": " + PlayerFailure.scrub(e.message))
                } catch (ignored: JSONException) {
                    // A name and a string
                }
            }

            sLastProbeEndMs = System.currentTimeMillis()

            return result
        }

        /**
         * The platform's lines about audio in the app's own log since then, and the native status of a refused track in them
         */
        @Throws(JSONException::class)
        private fun putLog(result: JSONObject, sinceWallMs: Long) {
            val lines: List<String>

            try {
                lines = sLogSource.read(sinceWallMs)
            } catch (e: Exception) {
                result.put("logError", e.javaClass.simpleName + ": " + PlayerFailure.scrub(e.message))
                return
            }

            // Each line once, in the order first seen, with how many times
            val counts = LinkedHashMap<String, Int>()
            // By pattern (see STATUS_PATTERNS), the last line's: the player's refusal is at the window's end
            val statuses = arrayOfNulls<Int>(STATUS_PATTERNS.size)
            var unreadable: String? = null

            for (line in lines) {
                val matcher = BRIEF_LINE.matcher(line)

                if (!matcher.matches()) {
                    // e.g. "--------- beginning of main", or logcat's own error
                    if (unreadable == null && !line.startsWith("---------") && line.trim().isNotEmpty()) {
                        unreadable = line
                    }

                    continue
                }

                val tag = matcher.group(2).trim()
                val message = matcher.group(3)

                if (!tag.lowercase(Locale.US).contains("audio") || message.startsWith(OWN_RETRY_LINE)) {
                    continue
                }

                for (i in STATUS_PATTERNS.indices) {
                    val found = findStatus(STATUS_PATTERNS[i], message)

                    if (found != null) {
                        statuses[i] = found
                    }
                }

                val entry = matcher.group(1) + "/" + tag + ": " + message
                val count = counts[entry]
                counts[entry] = if (count != null) count + 1 else 1
            }

            val log = JSONArray()
            // The last ones: the player's refusal is at the window's end, other audio warnings may come before it
            var skipped = Math.max(0, counts.size - MAX_LOG_LINES)

            for ((key, count) in counts) {
                if (skipped > 0) {
                    skipped--
                    continue
                }

                val line = if (key.length > MAX_LOG_LINE_CHARS) key.substring(0, MAX_LOG_LINE_CHARS) + "…" else key
                log.put(PlayerFailure.scrub(if (count > 1) line + " (x" + count + ")" else line))
            }

            var status: Int? = null

            // The most telling pattern's, whatever lines came before
            for (found in statuses) {
                if (found != null) {
                    status = found
                    break
                }
            }

            result.put("nativeStatus", status ?: JSONObject.NULL)
            result.put("log", log)

            if (counts.isEmpty() && unreadable != null) {
                result.put("logError", PlayerFailure.scrub(if (unreadable.length > MAX_LOG_LINE_CHARS)
                    unreadable.substring(0, MAX_LOG_LINE_CHARS) + "…" else unreadable))
            }
        }

        @Nullable
        private fun findStatus(pattern: Pattern, message: String): Int? {
            val matcher = pattern.matcher(message)

            if (matcher.find()) {
                try {
                    return matcher.group(1).toInt()
                } catch (e: NumberFormatException) {
                    // Too long: not a status
                }
            }

            return null
        }

        /**
         * The app's warnings and errors since then: an app reads its own log lines without a permission. -t with a time takes the lines
         * since it (Android 7+'s logcat reads seconds since the epoch) and exits once written.
         */
        @Throws(IOException::class)
        private fun readOwnLog(sinceWallMs: Long): List<String> {
            val since = String.format(Locale.US, "%d.%03d", sinceWallMs / 1000, sinceWallMs % 1000)
            val process = ProcessBuilder("logcat", "-d", "-v", "brief", "-t", since, "*:W")
                .redirectErrorStream(true)
                .start()
            val watchdog = Thread({
                try {
                    Thread.sleep(LOG_TIMEOUT_MS)
                    process.destroy()
                } catch (e: InterruptedException) {
                    // Exited in time
                }
            }, "AudioOutputProbe-log")
            watchdog.isDaemon = true
            watchdog.start()
            // The last ones: the player's refusal is at the end (logcat -d writes no more than its buffer holds)
            val lines = ArrayDeque<String>()

            try {
                BufferedReader(InputStreamReader(process.inputStream, StandardCharsets.UTF_8)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break

                        if (lines.size == MAX_LOG_READ_LINES) {
                            lines.removeFirst()
                        }

                        lines.addLast(line)
                    }
                }
            } finally {
                watchdog.interrupt()
                process.destroy()
            }

            return ArrayList(lines)
        }

        /**
         * A track of the config made and released at once. Never played. "noBufferSize" when the device's output gave none for it (see
         * AudioTrack#getMinBufferSize).
         */
        private fun tryTrack(sampleRate: Int, channelMask: Int, encoding: Int, bufferBytes: Int, isLowLatency: Boolean): String {
            if (bufferBytes <= 0) {
                return "noBufferSize"
            }

            var track: AudioTrack? = null

            try {
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelMask)
                    .setEncoding(encoding)
                    .build()

                val newTrack = if (isLowLatency && Build.VERSION.SDK_INT >= 26) {
                    AudioTrack.Builder()
                        .setAudioAttributes(attributes)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(bufferBytes)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                        .build()
                } else {
                    AudioTrack(attributes, format, bufferBytes, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE)
                }
                track = newTrack

                return if (newTrack.state == AudioTrack.STATE_INITIALIZED) "ok" else "refused"
            } catch (e: UnsupportedOperationException) {
                // AudioTrack.Builder's refusal: "Cannot create AudioTrack"
                return "refused"
            } catch (e: RuntimeException) {
                return e.javaClass.simpleName
            } finally {
                track?.release()
            }
        }

        @VisibleForTesting
        @JvmStatic
        internal fun resetForTesting() {
            sLogSource = LogSource { sinceWallMs -> readOwnLog(sinceWallMs) }
            sLastProbeEndMs = 0L
        }
    }
}
