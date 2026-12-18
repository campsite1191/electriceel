package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import android.content.Context;
import android.os.Build;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter;
import androidx.media3.exoplayer.SeekParameters;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.AudioAttributes;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import com.liskovsoft.sharedutils.helpers.DeviceHelpers;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.HeapContents;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;


/**
 * Builds the app's player: the buffer held to the device's memory, the audio focus and volume boost,
 * and the player's quirks (see #applyPlaybackFixes).
 */
public class PlayerFactory {
    private final int mMaxBufferBytes;
    // The buffer's allocator, counted for the heap's contents (see HeapContents): Media3's load control hands out per-player wrappers of it, so it is kept here as made.
    private androidx.media3.exoplayer.upstream.DefaultAllocator mAllocator;
    private final PlayerData mPlayerData;
    private final PlayerTweaksData mPlayerTweaksData;
    private VolumeBooster mVolumeBooster;
    private float mVolumeBoost;
    private ExoPlayer mPlayer;
    private static AudioAttributes sAudioAttributes;

    public PlayerFactory(Context context) {
        mPlayerData = PlayerData.instance(context);
        mPlayerTweaksData = PlayerTweaksData.instance(context);

        long deviceRam = DeviceHelpers.getDeviceRam(context);

        // If ram is too big, bigger then max int value DeviceRam will return a negative number...
        // use 196MB as that can only happens if device has more than 17GB of RAM, so 196 is enough and safe
        // https://github.com/yuliskov/SmartYouTubeTV/issues/532
        long ramBytes = deviceRam <= 0 ? 196_000_000 : deviceRam / 18;
        // The buffer is allocated on the app's heap, not the device's RAM: a third of it at most. 8 GB of RAM gave 442 MB for a 384 MB
        // heap, and a 4K60 video ran it out of memory at 383 MB (9E8WV5TE).
        long heapBytes = Runtime.getRuntime().maxMemory() / 3;
        mMaxBufferBytes = (int) Math.min(ramBytes, heapBytes);
    }

    public ExoPlayer createPlayer(Context context, DefaultRenderersFactory renderersFactory, DefaultTrackSelector trackSelector) {
        DefaultLoadControl loadControl = createLoadControl();

        // HDR fix?
        //trackSelector.setParameters(trackSelector.buildUponParameters().setTunnelingAudioSessionId(C.generateAudioSessionIdV21(context)));

        // Its decisions not to load are timed in video starts (see VideoStarts).
        // Media3's stuck-playback detector (a StuckPlayerException arrives as a player error): its 600 s defaults
        // would never fire in a viewing session. A minute buffering, a frozen position while "playing", or two
        // minutes suppressed is a genuine stall our own fixers shouldn't have to outwait.
        ExoPlayer.Builder.experimentalEnableStuckPlayingDetection = true;

        // The one bandwidth meter (the data sources feed the singleton, see PlayerMediaSourceFactory): the
        // player's estimates must be the same numbers.
        final DefaultBandwidthMeter bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(context);

        ExoPlayer player = new ExoPlayer.Builder(context)
                .setRenderersFactory(renderersFactory)
                .setTrackSelector(trackSelector)
                .setLoadControl(new TimedLoadControl(loadControl))
                .setBandwidthMeter(bandwidthMeter)
                // The app owns Surface#setFrameRate (see ExoPlayerController#setVideoFrameRateHint and AutoFrameRateController):
                // Media3's own helper must not overwrite the AFR target rate with the media's estimated rate.
                .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
                .setStuckBufferingDetectionTimeoutMs(60_000)
                .setStuckPlayingDetectionTimeoutMs(30_000)
                .setStuckPlayingNotEndingTimeoutMs(60_000)
                .setStuckSuppressedDetectionTimeoutMs(120_000)
                .build();
        // On only during a seek gesture (see ScrubbingMode)
        ScrubbingMode.configure(player);
        // Its buffer is the heap's: counted with what else the heap holds (see HeapContents)
        HeapContents.onPlayerMade(player, mAllocator);

        //enableAudioFocus(player);

        // Lead to numbered errors
        //player.setRepeatMode(Player.REPEAT_MODE_ONE);

        // Fix still image while audio is playing (happens after format change or exit from sleep)
        //player.setPlayWhenReady(true);

        applyPlaybackFixes(player);

        // The video's real frame rate, 59.94 or 60, for the AFR (see AutoFrameRateHelper#getPlayFrameRate)
        FrameRateMeter.install(context);

        setupAudioFocus(player);

        setupVolumeBoost(player);

        mPlayer = player;

        return player;
    }

    private static AudioAttributes getAudioAttributes() {
        if (sAudioAttributes == null) {
            sAudioAttributes = new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build();
        }

        return sAudioAttributes;
    }

    /**
     * Increase player's min/max buffer size to 60 secs
     * @return load control
     */
    private DefaultLoadControl createLoadControl() {
        DefaultLoadControl.Builder baseBuilder = new DefaultLoadControl.Builder();

        // Default values
        //DefaultLoadControl.DEFAULT_MIN_BUFFER_MS // 15_000
        //DefaultLoadControl.DEFAULT_MAX_BUFFER_MS // 50_000
        //DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS // 2_500
        //DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS // 5_000

        // Default values
        int minBufferMs = 30_000;
        int maxBufferMs = 30_000;
        int bufferForPlaybackMs = 2_500;
        int bufferForPlaybackAfterRebufferMs = 5_000;

        // The samples from the keyframe before the position are kept: a resume goes back to it inside the buffer, rather than loading
        // its segment again (see ExoPlayerController#setResumePositionMs). Up to a keyframe interval of video played.
        baseBuilder.setBackBuffer(0, true);
        // ExoPlayer 2's default, Media3 changed it to false: the time first unless a byte limit is applied (see #applyByteLimit)
        baseBuilder.setPrioritizeTimeOverSizeThresholds(true);

        switch (mPlayerData.getVideoBufferType()) {
            case PlayerData.BUFFER_HIGHEST:
                minBufferMs = 50_000;
                maxBufferMs = 100_000;
                // Infinite buffer works awfully on live streams. Constant stuttering.
                //maxBufferMs = 36_000_000; // technical infinity, recommended here a very high number, the max will be based on setTargetBufferBytes() value
                applyByteLimit(baseBuilder);
                break;
            case PlayerData.BUFFER_HIGH:
                minBufferMs = 50_000;
                maxBufferMs = 50_000;
                applyByteLimit(baseBuilder);
                break;
            case PlayerData.BUFFER_MEDIUM:
                //minBufferMs = 30_000;
                //maxBufferMs = 30_000;
                break;
            case PlayerData.BUFFER_LOW:
                minBufferMs = 5_000; // LIVE fix
                maxBufferMs = 5_000; // LIVE fix
                //bufferForPlaybackMs = 1_000;
                //bufferForPlaybackAfterRebufferMs = 1_000;
                break;
        }

        baseBuilder
                .setBufferDurationsMs(minBufferMs, maxBufferMs, bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs);

        mAllocator = new androidx.media3.exoplayer.upstream.DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE);
        baseBuilder.setAllocator(mAllocator);

        return baseBuilder.build();
    }

    /**
     * The high buffers' durations, held to the bytes the heap has room for (see mMaxBufferBytes). The durations alone let a 4K60 video
     * at 44 Mbps buffer 275 MB ahead, and as much again behind with the 50 s back buffer these kept, on a 384 MB heap: HD8DF2S4 #2 ran
     * out of memory at 383 MB (on the main thread, its subtitles' menu the victim). The byte target is the limit below the minimum
     * duration too: ExoPlayer's default puts the time first and loads to the minimum whatever the bytes (the target only applied past
     * 50 s, as HIGHEST's did). The back buffer is only the keyframe before the position, as the others': the bytes behind count toward
     * the same target, and 50 s of them at such a bitrate would fill it alone, leaving nothing to load ahead.
     */
    private void applyByteLimit(DefaultLoadControl.Builder builder) {
        builder.setTargetBufferBytes(mMaxBufferBytes);
        builder.setPrioritizeTimeOverSizeThresholds(false);
    }

    private void setupVolumeBoost(ExoPlayer player) {
        // 5.1 audio cannot be boosted (format isn't supported error)
        // also, other 2.0 tracks in 5.1 group is already too loud. so cancel them too.
        float volume = mPlayerTweaksData.isPlayerAutoVolumeEnabled() ? mPlayerData.getPlayerVolume() * 2.0f : mPlayerData.getPlayerVolume();
        if (volume > 1f && Build.VERSION.SDK_INT >= 19) {
            mVolumeBooster = new VolumeBooster(true, volume, player);
            player.addListener(mVolumeBooster);
        }
        mVolumeBoost = Math.max(volume, 1f);
    }

    /**
     * Manage audio focus. E.g. use Spotify when audio is disabled.
     */
    private void setupAudioFocus(ExoPlayer player) {
        if (player != null && mPlayerTweaksData.isAudioFocusEnabled()) {
            try {
                player.setAudioAttributes(getAudioAttributes(), true);
            } catch (SecurityException e) { // uid 10390 not allowed to perform TAKE_AUDIO_FOCUS
                e.printStackTrace();
            }
        }
    }

    private void applyPlaybackFixes(ExoPlayer player) {
        // Try to fix decoder error on Nvidia Shield 2019.
        // Init resources as early as possible.
        //player.setForegroundMode(true);
        // NOTE: Avoid using seekParameters. ContentBlock hangs because of constant skipping to the segment start.
        // ContentBlock hangs on the last segment: https://www.youtube.com/watch?v=pYymRbfjKv8

        // Fix seeking on TextureView (some devices only)
        if (mPlayerTweaksData.isTextureViewEnabled()) {
            // Also, live stream (dash) seeking fix
            player.setSeekParameters(SeekParameters.CLOSEST_SYNC);
        }
    }

    public float getVolumeBoost() {
        return mVolumeBoost;
    }

    public void release() {
        if (mVolumeBooster != null) {
            mVolumeBooster.release();
        }

        if (mPlayer != null && mVolumeBooster != null) {
            mPlayer.removeListener(mVolumeBooster);
        }

        mVolumeBooster = null;
        mPlayer = null;
    }
}
