package com.campsite1191.cove.media.youtubeapi.innertube.models

import com.campsite1191.cove.media.youtubeapi.common.models.gen.TextItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ThumbnailItem
import kotlinx.serialization.Serializable

@Serializable
internal data class PlayerResult(
    val playabilityStatus: PlayabilityStatus? = null,
    val streamingData: StreamingData? = null,
    val playerConfig: PlayerConfig? = null,
    val captions: Captions? = null,
    val videoDetails: VideoDetails? = null,
    val storyboards: Storyboards? = null,
    val microformat: Microformat? = null,
    val paidContentOverlay: PaidContentOverlay? = null,
    val playbackTracking: PlaybackTracking? = null
) {
    @Serializable
    data class PlayabilityStatus(
        val status: String? = null,
        val reason: String? = null,
        val playableInEmbed: Boolean? = null,
        val errorScreen: ErrorScreen? = null,
        /**
         * Of one refused for the viewer's age (see VideoInfo#isAgeGated)
         */
        val desktopLegacyAgeGateReason: Int? = null
    ) {
        @Serializable
        data class ErrorScreen(
            val playerLegacyDesktopYpcTrailerRenderer: PlayerLegacyDesktopYpcTrailerRenderer? = null,
            val playerErrorMessageRenderer: PlayerErrorMessageRenderer? = null
        ) {
            @Serializable
            data class PlayerLegacyDesktopYpcTrailerRenderer(
                val trailerVideoId: String? = null
            )

            @Serializable
            data class PlayerErrorMessageRenderer(
                val subreason: TextItem? = null
            )
        }
    }

    @Serializable
    data class PlayerConfig(
        val mediaCommonConfig: MediaCommonConfig? = null,
        val audioConfig: AudioConfig? = null
    ) {
        @Serializable
        data class MediaCommonConfig(
            val mediaUstreamerRequestConfig: MediaUstreamerRequestConfig? = null
        ) {
            @Serializable
            data class MediaUstreamerRequestConfig(
                val videoPlaybackUstreamerConfig: String? = null
            )
        }

        @Serializable
        data class AudioConfig(
            val loudnessDb: Float? = null
        )
    }

    @Serializable
    data class Captions(
        val playerCaptionsTracklistRenderer: PlayerCaptionsTracklistRenderer? = null
    ) {
        @Serializable
        data class PlayerCaptionsTracklistRenderer(
            val captionTracks: List<CaptionTrack>? = null,
            val translationLanguages: List<TranslationLanguage>? = null
        )
    }

    @Serializable
    data class Storyboards(
        val playerStoryboardSpecRenderer: StoryboardSpecRenderer? = null,
        val playerLiveStoryboardSpecRenderer: StoryboardSpecRenderer? = null
    ) {
        @Serializable
        data class StoryboardSpecRenderer(
            val spec: String? = null
        )
    }

    @Serializable
    data class Microformat(
        val playerMicroformatRenderer: PlayerMicroformatRenderer? = null
    ) {
        @Serializable
        data class PlayerMicroformatRenderer(
            val liveBroadcastDetails: LiveBroadcastDetails? = null,
            val uploadDate: String? = null
        ) {
            @Serializable
            data class LiveBroadcastDetails(
                val startTimestamp: String? = null
            )
        }
    }

    @Serializable
    data class PaidContentOverlay(
        val paidContentOverlayRenderer: PaidContentOverlayRenderer? = null
    ) {
        @Serializable
        data class PaidContentOverlayRenderer(
            val text: TextItem? = null
        )
    }

    @Serializable
    data class PlaybackTracking(
        val videostatsPlaybackUrl: VideostatsUrl? = null,
        val videostatsWatchtimeUrl: VideostatsUrl? = null
    ) {
        @Serializable
        data class VideostatsUrl(
            val baseUrl: String? = null
        )
    }
}

@Serializable
internal data class StreamingData(
    val expiresInSeconds: String? = null,
    val formats: List<StreamingFormat>? = null,
    val adaptiveFormats: List<StreamingFormat>? = null,
    val serverAbrStreamingUrl: String? = null,
    val hlsManifestUrl: String? = null,
    val dashManifestUrl: String? = null
)

@Serializable
internal data class StreamingFormat(
    // BaseFormat
    val itag: Int? = null,
    val mimeType: String? = null,
    val bitrate: Int? = null,
    val width: Int? = null,
    val height: Int? = null,
    val lastModified: String? = null,
    val contentLength: String? = null,
    val quality: String? = null,
    val fps: Int? = null,
    val qualityLabel: String? = null,
    val projectionType: String? = null,
    val xtags: String? = null,
    val averageBitrate: Int? = null,
    val approxDurationMs: String? = null,
    val targetDurationSec: Int? = null,
    val maxDvrDurationSec: Int? = null,
    val qualityOrdinal: String? = null,
    // audio
    val highReplication: Boolean? = null,
    val audioTrack: AudioTrack? = null,
    val audioSampleRate: String? = null,
    val audioChannels: Int? = null,
    val loudnessDb: Float? = null,
    val trackAbsoluteLoudnessLkfs: Float? = null,
    val isDrc: Boolean? = null,
    val isVb: Boolean? = null,
    /**
     * New format type FORMAT_STREAM_TYPE_OTF or null
     */
    val type: String? = null, // OTF
    // Old, DASH values
    val url: String? = null,
    val cipher: String? = null,
    val signatureCipher: String? = null,

    // LegacyFormat
    val audioQuality: String? = null,

    // AdaptiveFormat
    val initRange: Range? = null,
    val indexRange: Range? = null,

    // A live stream's caption format (text/mp4): the caption track it carries
    val captionTrack: FormatCaptionTrack? = null
) {
    @Serializable
    data class Range(
        val start: String? = null,
        val end: String? = null
    )
}

@Serializable
internal data class FormatCaptionTrack(
    val displayName: String? = null,
    val vssId: String? = null,
    val languageCode: String? = null,
    val kind: String? = null
)

@Serializable
internal data class AudioTrack(
    val displayName: String? = null,
    val id: String? = null,
    val audioIsDefault: Boolean? = null,
    val isAutoDubbed: Boolean? = null
)

@Serializable
internal data class CaptionTrack(
    val baseUrl: String? = null,
    val isTranslatable: Boolean? = null,
    val languageCode: String? = null,
    val vssId: String? = null,
    val name: TextItem? = null,
    val kind: String? = null
)

@Serializable
internal data class TranslationLanguage(
    val languageCode: String? = null,
    val languageName: TextItem? = null
)

@Serializable
internal data class VideoDetails(
    val lengthSeconds: String? = null,
    val title: String? = null,
    val channelId: String? = null,
    val videoId: String? = null,
    val shortDescription: String? = null,
    val viewCount: String? = null,
    val author: String? = null,
    val isLive: Boolean? = null,
    val isLiveContent: Boolean? = null,
    val isOwnerViewing: Boolean? = null,
    val thumbnail: ThumbnailItem? = null,
    val isLowLatencyLiveStream: Boolean? = null,
    // Of a live stream. Null when the answer doesn't say.
    val isLiveDvrEnabled: Boolean? = null
)
