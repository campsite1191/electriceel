package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import java.util.HashSet
import java.util.LinkedHashMap
import java.util.Locale
import java.util.regex.Pattern

/**
 * The kinds of video (a codec at a size and the frame rate it's decoded at, e.g. "av1 1080p75") that dropped frames on the device with a
 * decoder that declares the video's frame rate (see ErrorFixerController#onHealthFailure), and the videos they did so on. Kept across
 * runs: the device's decoders drop them in every run alike, and each run paid two videos of drops to learn it again. A video's is kept
 * KEEP_MS (e.g. a firmware update may mend the decoder).
 *
 * The rate is the video's times the playback speed: a Sansui's AV1 and AVC 1080p50 dropped frames on video after video at 1.5x, 75 frames
 * a second (6-14 % of AV1's first 10 s), and none at 1x (27XPFNZC: 0 and 1 of 523 and 532; AV1 1080p60 0 and 1), while VP9 1080p50 kept
 * up at 1.5x (9 of 808, 0HCC641V). Kept by the video's own rate, 1.5x drops took AV1 and AVC 1080p50 off at 1x too (0HCC641V,
 * 27XPFNZC, Y36K953Z: the speed was found only from the position against the time).
 *
 * A codec and size that dropped at one rate drops at every higher one: the videos of a kind are counted with those of the same codec and
 * size at lower rates. FBHSKBXY #1: VP9 720p dropped at 2.05x ("vp9 720p62"), then at 2.15x ("vp9 720p65") the kind had no history.
 * Nor does a bigger size keep up at a rate a smaller one dropped at: they're counted with those of the same codec at smaller sizes too.
 * QERERR7C: AV1 720p dropped at 2x ("av1 720p120"), and the next run went straight to AV1 1440p at 2x ("av1 1440p120", no history),
 * 45,214 frames dropped.
 *
 * Not the drops of a device that held (its main thread, a late sample, a still picture, see ErrorFixerController#onHealthFailure): a
 * start's burst at a 0.5-1.1 s hold put VP9 and AVC 720p60 here on the Proeletronic box and the HKC (A82ZMX0Z #9-#12, #15), AVC 1080p25
 * and 720p30 on the Skyworth (MGVXCBXR #2, #3), and, most likely from such a burst, a VP9 720p kind of 30 fps or less sent the
 * Proeletronic's 720p60 to AVC 720p30 over VP9 720p30 (H39TZ5YD #1, EQ82C19S #2, #3).
 */
object FrameDropCodecs {
    private const val PREFS = "frame_drop_kinds"

    /**
     * Cleared once (see #getPrefs). Of the apps that kept the kinds by the video's own frame rate, whatever the speed (see above): what
     * they kept isn't known to be of 1x. Of the apps that counted the drops of a device that held (see above): what they kept is mostly
     * those, kept 30 days, and a codec a start's burst put here would have been left on its next drops.
     */
    private val OLD_PREFS = arrayOf("frame_drop_codecs", "frame_drop_rates")
    private var isOldCleared = false

    @JvmField
    @VisibleForTesting
    val KEEP_MS = 30L * 24 * 60 * 60 * 1_000

    /**
     * Of a kind, the latest videos kept: a few more than it takes to tell it (see ErrorFixerController#FRAME_DROP_VIDEOS)
     */
    @JvmField
    @VisibleForTesting
    val MAX_VIDEOS = 4

    /**
     * The kinds kept, the one that dropped frames longest ago going first
     */
    @JvmField
    @VisibleForTesting
    val MAX_KINDS = 16

    @JvmField
    @VisibleForTesting
    var clock: Clock = Clock { System.currentTimeMillis() }

    /**
     * Of kindOf: the codec ("vp9"), the size (720), then the rate
     */
    private val CODEC_SIZE_RATE: Pattern = Pattern.compile("^(.+) (\\d{1,4})p(\\d{1,4})$")

    /**
     * E.g. "av1 1080p75" for a 1080p50 video at 1.5x
     *
     * @param size the shorter side, as 1080 of 1920x1080 (or of 1080x1920)
     * @param frameRate the video's
     * @param speed the playback's, 1 for the normal speed: the decoder decodes frameRate times it a second
     */
    @JvmStatic
    fun kindOf(codec: String, size: Int, frameRate: Float, speed: Float): String =
        String.format(Locale.US, "%s %dp%d", codec, size, Math.round(frameRate * (if (speed > 0) speed else 1f)))

    /**
     * The video dropped frames on the kind
     *
     * @return how many videos have, this one included, at its rate or a lower one (see #count). 0 with no context (e.g. the player's
     * controllers torn down).
     */
    @JvmStatic
    @Synchronized
    fun add(context: Context?, kind: String, videoId: String): Int {
        if (context == null) {
            return 0
        }

        val prefs = getPrefs(context)
        val now = clock.now()
        val videos = read(prefs.getString(kind, null), now)
        val isNewKind = !prefs.contains(kind)
        // The latest last
        videos.remove(videoId)
        videos[videoId] = now

        val oldest = videos.keys.iterator()

        while (videos.size > MAX_VIDEOS) {
            oldest.next()
            oldest.remove()
        }

        val editor = prefs.edit().putString(kind, write(videos))

        if (isNewKind && prefs.all.size >= MAX_KINDS) {
            val stalest = findStalest(prefs, now)

            if (stalest != null) {
                editor.remove(stalest)
            }
        }

        editor.apply()

        val all = collect(prefs, kind, now)
        all.addAll(videos.keys)

        return all.size
    }

    /**
     * Some video dropped frames on the kind, within KEEP_MS
     */
    @JvmStatic
    @Synchronized
    fun hasDropped(context: Context?, kind: String?): Boolean = count(context, kind) > 0

    /**
     * How many videos dropped frames on the kind, within KEEP_MS (up to MAX_VIDEOS of each kind): at its rate, or a lower one of the same
     * codec and size (a decoder that drops at 62 frames a second drops at 65), or at a rate no higher at a smaller size of the codec
     */
    @JvmStatic
    @Synchronized
    fun count(context: Context?, kind: String?): Int =
        if (context != null && kind != null) collect(getPrefs(context), kind, clock.now()).size else 0

    /**
     * The video itself dropped frames on the kind, within KEEP_MS, as #count counts it: what it dropped at is no one video's quirk for it
     */
    @JvmStatic
    @Synchronized
    fun hasVideo(context: Context?, kind: String?, videoId: String?): Boolean =
        context != null && kind != null && videoId != null &&
            collect(getPrefs(context), kind, clock.now()).contains(videoId)

    /**
     * The videos of the kind, of the kinds of its codec and size at a lower rate, and of its codec at a smaller size and a rate no higher
     */
    private fun collect(prefs: SharedPreferences, kind: String, now: Long): MutableSet<String> {
        val videos = HashSet(read(prefs.getString(kind, null), now).keys)
        val matcher = CODEC_SIZE_RATE.matcher(kind)

        if (!matcher.matches()) {
            return videos
        }

        val codec = matcher.group(1)
        val size = matcher.group(2).toInt()
        val rate = matcher.group(3).toInt()

        for (entry in prefs.all.entries) {
            val other = CODEC_SIZE_RATE.matcher(entry.key)
            val value = entry.value

            if (!other.matches() || codec != other.group(1) || value !is String) {
                continue
            }

            val otherSize = other.group(2).toInt()
            val otherRate = other.group(3).toInt()

            if (otherSize == size && otherRate < rate || otherSize < size && otherRate <= rate) {
                videos.addAll(read(value, now).keys)
            }
        }

        return videos
    }

    /**
     * The kind whose latest drops are the oldest
     */
    private fun findStalest(prefs: SharedPreferences, now: Long): String? {
        var stalest: String? = null
        var stalestMs = Long.MAX_VALUE

        for (entry in prefs.all.entries) {
            var latestMs = Long.MIN_VALUE
            val value = entry.value

            for (ms in read(if (value is String) value else null, now).values) {
                latestMs = maxOf(latestMs, ms)
            }

            if (latestMs < stalestMs) {
                stalest = entry.key
                stalestMs = latestMs
            }
        }

        return stalest
    }

    /**
     * "videoId:ms,videoId:ms", oldest first: a video ID has no ':' nor ','. Those older than KEEP_MS left out.
     */
    private fun read(value: String?, now: Long): MutableMap<String, Long> {
        val videos = LinkedHashMap<String, Long>()

        if (value.isNullOrEmpty()) {
            return videos
        }

        for (item in value.split(",")) {
            val colon = item.lastIndexOf(':')

            if (colon <= 0) {
                continue
            }

            try {
                val ms = item.substring(colon + 1).toLong()

                if (now - ms <= KEEP_MS) {
                    videos[item.substring(0, colon)] = ms
                }
            } catch (e: NumberFormatException) {
                // Not one of ours
            }
        }

        return videos
    }

    private fun write(videos: Map<String, Long>): String {
        val value = StringBuilder()

        for (video in videos.entries) {
            if (value.isNotEmpty()) {
                value.append(',')
            }

            value.append(video.key).append(':').append(video.value)
        }

        return value.toString()
    }

    @JvmStatic
    @VisibleForTesting
    @Synchronized
    fun resetForTesting() {
        isOldCleared = false
    }

    private fun getPrefs(context: Context): SharedPreferences {
        val app = context.applicationContext

        if (!isOldCleared) {
            isOldCleared = true

            for (name in OLD_PREFS) {
                val old = app.getSharedPreferences(name, Context.MODE_PRIVATE)

                if (old.all.isNotEmpty()) {
                    old.edit().clear().apply()
                }
            }
        }

        return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    fun interface Clock {
        fun now(): Long
    }
}
