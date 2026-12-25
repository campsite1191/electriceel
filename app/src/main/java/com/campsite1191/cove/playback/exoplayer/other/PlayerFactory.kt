package com.campsite1191.cove.playback.exoplayer.other
import android.content.Context
import android.os.Build
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.util.helpers.DeviceHelpers
import kotlin.math.max
import kotlin.math.min


/**
 * Builds the app's player: the buffer held to the device's memory, the audio focus and volume boost,
 * and the player's quirks (see #applyPlaybackFixes).
 */
class PlayerFactory(context: Context) {
    private val maxBufferBytes: Int
    private var allocator: DefaultAllocator? = null
    private val playerData = PlayerDataEntryPoint.from(context)
    private val playerTweaksData = PlayerTweaksDataEntryPoint.from(context)
    private var volumeBooster: VolumeBooster? = null
    private var volumeBoost = 0f
    private var player: ExoPlayer? = null

    init {
        val deviceRam = DeviceHelpers.getDeviceRam(context)

        // If ram is too big, bigger then max int value DeviceRam will return a negative number...
        // use 196MB as that can only happens if device has more than 17GB of RAM, so 196 is enough and safe
        // https://github.com/yuliskov/SmartYouTubeTV/issues/532
        val ramBytes = if (deviceRam <= 0) 196_000_000 else deviceRam / 18
        // The buffer is allocated on the app's heap, not the device's RAM: a third of it at most. 8 GB of RAM gave 442 MB for a 384 MB
        // heap, and a 4K60 video ran it out of memory at 383 MB (9E8WV5TE).
        val heapBytes = Runtime.getRuntime().maxMemory() / 3
        maxBufferBytes = min(ramBytes, heapBytes).toInt()
    }

    fun createPlayer(
        context: Context,
        renderersFactory: DefaultRenderersFactory,
        trackSelector: DefaultTrackSelector
    ): ExoPlayer {
        val loadControl = createLoadControl()

        // HDR fix?
        // trackSelector.setParameters(trackSelector.buildUponParameters().setTunnelingAudioSessionId(C.generateAudioSessionIdV21(context)));

        // Media3's stuck-playback detector (a StuckPlayerException arrives as a player error): its 600 s defaults
        // would never fire in a viewing session. A minute buffering, a frozen position while "playing", or two
        // minutes suppressed is a genuine stall our own fixers shouldn't have to outwait.
        ExoPlayer.Builder.experimentalEnableStuckPlayingDetection = true

        // The one bandwidth meter (the data sources feed the singleton, see PlayerMediaSourceFactory): the
        // player's estimates must be the same numbers.
        val bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(context)

        val newPlayer = ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(TimedLoadControl(loadControl))
            .setBandwidthMeter(bandwidthMeter)
            // Pause rather than route audio to the TV speakers when a headset disconnects.
            .setHandleAudioBecomingNoisy(true)
            // This app doesn't support screen-off playback, so don't hold a CPU wake lock for it.
            .setWakeMode(C.WAKE_MODE_NONE)
            // Keep playback metrics in the app's local diagnostics, not Android platform diagnostics.
            .setUsePlatformDiagnostics(false)
            // The app owns Surface#setFrameRate (see ExoPlayerController#setVideoFrameRateHint and AutoFrameRateController):
            // Media3's own helper must not overwrite the AFR target rate with the media's estimated rate.
            .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
            .setStuckBufferingDetectionTimeoutMs(60_000)
            .setStuckPlayingDetectionTimeoutMs(30_000)
            .setStuckPlayingNotEndingTimeoutMs(60_000)
            .setStuckSuppressedDetectionTimeoutMs(120_000)
            .build()
        // On only during a seek gesture (see ScrubbingMode)
        ScrubbingMode.configure(newPlayer)
        // enableAudioFocus(player);

        // Lead to numbered errors
        // player.setRepeatMode(Player.REPEAT_MODE_ONE);

        // Fix still image while audio is playing (happens after format change or exit from sleep)
        // player.setPlayWhenReady(true);

        applyPlaybackFixes(newPlayer)

        // The video's real frame rate, 59.94 or 60, for the AFR (see AutoFrameRateHelper#getPlayFrameRate)
        FrameRateMeter.install(context)

        setupAudioFocus(newPlayer)

        setupVolumeBoost(newPlayer)

        player = newPlayer

        return newPlayer
    }

    private val audioAttributesValue: AudioAttributes get() {
        val current = audioAttributes
        if (current != null) {
            return current
        }

        return AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
            .also { audioAttributes = it }
    }

    /**
     * Increase player's min/max buffer size to 60 secs
     * @return load control
     */
    private fun createLoadControl(): DefaultLoadControl {
        val baseBuilder = DefaultLoadControl.Builder()

        // Default values
        // DefaultLoadControl.DEFAULT_MIN_BUFFER_MS // 15_000
        // DefaultLoadControl.DEFAULT_MAX_BUFFER_MS // 50_000
        // DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS // 2_500
        // DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS // 5_000

        // Default values
        var minBufferMs = 30_000
        var maxBufferMs = 30_000
        // The first frame waits for this much: 1 s starts sooner, the rebuffer below is what guards against a quick stall again
        val bufferForPlaybackMs = 1_000
        val bufferForPlaybackAfterRebufferMs = 5_000

        // ExoPlayer 2's default, Media3 changed it to false: the time first unless a byte limit is applied (see #applyByteLimit)
        baseBuilder.setPrioritizeTimeOverSizeThresholds(true)

        when (playerData.videoBufferType) {
            PlayerConstants.BUFFER_HIGHEST -> {
                minBufferMs = 50_000
                maxBufferMs = 100_000
                // Infinite buffer works awfully on live streams. Constant stuttering.
                // maxBufferMs = 36_000_000; // technical infinity, recommended here a very high number, the max will be based on setTargetBufferBytes() value
                applyByteLimit(baseBuilder)
            }

            PlayerConstants.BUFFER_HIGH -> {
                minBufferMs = 50_000
                maxBufferMs = 50_000
                applyByteLimit(baseBuilder)
            }

            PlayerConstants.BUFFER_MEDIUM -> {
                // minBufferMs = 30_000;
                // maxBufferMs = 30_000;
                // As HIGHEST: the time alone would let a 4K60 video hold more than the heap has room for
                applyByteLimit(baseBuilder)
            }

            PlayerConstants.BUFFER_LOW -> {
                minBufferMs = 5_000 // LIVE fix
                maxBufferMs = 5_000 // LIVE fix
                // bufferForPlaybackMs = 1_000;
                // bufferForPlaybackAfterRebufferMs = 1_000;
            }
        }

        baseBuilder.setBufferDurationsMs(minBufferMs, maxBufferMs, bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs)

        val allocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE)
        this.allocator = allocator
        baseBuilder.setAllocator(allocator)

        return baseBuilder.build()
    }

    /**
     * The buffers' durations, held to the bytes the heap has room for (see maxBufferBytes). The durations alone let a 4K60 video at
     * 44 Mbps buffer 275 MB ahead, on a 384 MB heap: HD8DF2S4 #2 ran out of memory at 383 MB (on the main thread, its subtitles' menu
     * the victim). The byte target is the limit below the minimum duration too: ExoPlayer's default puts the time first and loads to
     * the minimum whatever the bytes (the target only applied past 50 s, as HIGHEST's did).
     */
    private fun applyByteLimit(builder: DefaultLoadControl.Builder) {
        builder.setTargetBufferBytes(maxBufferBytes)
        builder.setPrioritizeTimeOverSizeThresholds(false)
    }

    private fun setupVolumeBoost(player: ExoPlayer) {
        // 5.1 audio cannot be boosted (format isn't supported error)
        // also, other 2.0 tracks in 5.1 group is already too loud. so cancel them too.
        val volume = if (playerTweaksData.isPlayerAutoVolumeEnabled) {
            playerData.playerVolume * 2.0f
        } else {
            playerData.playerVolume
        }
        if (volume > 1f) {
            val booster = VolumeBooster(true, volume, player)
            volumeBooster = booster
            player.addListener(booster)
        }
        volumeBoost = max(volume, 1f)
    }

    /**
     * Manage audio focus. E.g. use Spotify when audio is disabled.
     */
    private fun setupAudioFocus(player: ExoPlayer) {
        if (playerTweaksData.isAudioFocusEnabled) {
            try {
                player.setAudioAttributes(audioAttributesValue, true)
            } catch (e: SecurityException) { // uid 10390 not allowed to perform TAKE_AUDIO_FOCUS
                e.printStackTrace()
            }
        }
    }

    private fun applyPlaybackFixes(player: ExoPlayer) {
        // Try to fix decoder error on Nvidia Shield 2019.
        // Init resources as early as possible.
        // player.setForegroundMode(true);
        // NOTE: Avoid using seekParameters. ContentBlock hangs because of constant skipping to the segment start.
        // ContentBlock hangs on the last segment: https://www.youtube.com/watch?v=pYymRbfjKv8

        // Fix seeking on TextureView (some devices only)
        if (playerTweaksData.isTextureViewEnabled) {
            // Also, live stream (dash) seeking fix
            player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        }
    }

    val volumeBoostValue: Float get() = volumeBoost

    fun release() {
        val booster = volumeBooster
        if (booster != null) {
            booster.release()
        }

        val player = player
        if (player != null && booster != null) {
            player.removeListener(booster)
        }

        volumeBooster = null
        this.player = null
    }

    private companion object {
        private var audioAttributes: AudioAttributes? = null
    }
}
