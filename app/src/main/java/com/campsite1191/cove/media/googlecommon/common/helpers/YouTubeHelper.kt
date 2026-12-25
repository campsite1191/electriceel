package com.campsite1191.cove.media.googlecommon.common.helpers

import android.net.Uri
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItem
import com.campsite1191.cove.media.youtubeapi.service.internal.ContentFilter
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.util.Locale

internal object YouTubeHelper {
    const val TEXT_DELIM = "•"
    const val TEXT_DELIM_ALT = "·"

    // private const val SHORTS_LEN_MS = 61_000
    private const val SHORTS_LEN_MS = 90_000L
    private const val SHORTS_LEN_MAX_MS = 3 * 60_000L
    private const val CHANNEL_KEY = "channel"
    private const val CHANNEL_ALT_KEY = "c"
    private const val HYPHEN_SIGN = "\u2010"

    /**
     * Find optimal thumbnail for tv screen<br/>
     * For Kotlin counterpart see: com.campsite1191.cove.media.youtubeapi.common.models.gen.CommonHelperKt#getOptimalResThumbnailUrl(ThumbnailItem)
     */
    fun findOptimalResThumbnailUrl(thumbnails: List<Thumbnail>?): String? {
        if (thumbnails == null || thumbnails.isEmpty()) {
            return null
        }

        // The largest available: maxresdefault when the server lists it, else the best it has (sddefault and below)
        return thumbnails[thumbnails.size - 1].urlProp
    }

    /**
     * For Kotlin counterpart see: com.campsite1191.cove.media.youtubeapi.common.models.gen.CommonHelperKt#getHighResThumbnailUrl(ThumbnailItem)
     */
    fun findHighResThumbnailUrl(thumbnails: List<Thumbnail>?): String? {
        if (thumbnails == null) {
            return null
        }

        val size = thumbnails.size

        if (size == 0) {
            return null
        }

        return thumbnails[size - 1].urlProp
    }

    /**
     * Taller than wide, as the thumbnails of shorts are (e.g. 405x720): the first thumbnail with its size. False when none has it.<br/>
     * For Kotlin counterpart see: com.campsite1191.cove.media.youtubeapi.common.models.gen.CommonHelperKt#isPortrait(ThumbnailItem)
     */
    fun isPortrait(thumbnails: List<Thumbnail>?): Boolean {
        if (thumbnails == null) {
            return false
        }

        for (thumbnail in thumbnails) {
            if (thumbnail != null && thumbnail.widthProp > 0 && thumbnail.heightProp > 0) {
                return thumbnail.heightProp > thumbnail.widthProp
            }
        }

        return false
    }

    /**
     * Additional video info such as user, published etc.
     */
    fun createInfo(vararg items: Any?): CharSequence? = ServiceHelper.createInfo(*items)

    fun extractNextKey(mediaGroup: MediaGroup?): String? {
        var result: String? = null

        if (mediaGroup is YouTubeMediaGroup) {
            result = mediaGroup.nextPageKeyValue
        } else if (mediaGroup is SuggestionsGroup) {
            result = mediaGroup.nextPageKey
        }

        return result
    }

    fun filterIfNeeded(mediaGroup: MediaGroup?) {
        if (mediaGroup == null) {
            return
        }

        val rawItems = mediaGroup.mediaItems ?: return

        @Suppress("UNCHECKED_CAST")
        val mediaItems = rawItems as MutableList<MediaItem?>

        if (mediaGroup.type == MediaGroup.TYPE_SUBSCRIPTIONS) {
            // LIVE & UPCOMING videos always on top
            mediaItems.sortWith(
                Comparator { o1, o2 ->
                    val item1 = requireNotNull(o1)
                    val item2 = requireNotNull(o2)
                    if (item1.isLive == item2.isLive && item1.isUpcoming == item2.isUpcoming) {
                        0
                    } else if (item1.isLive || (item1.isUpcoming && !item2.isLive)) {
                        -1
                    } else {
                        1
                    }
                }
            )
        }

        // The group is used again for the next page (see YouTubeMediaGroup.create): not the items of the page before
        if (mediaGroup is YouTubeMediaGroup) {
            mediaGroup.updateAllMediaItems(null)
        }

        if (GlobalPreferencesEntryPoint.isInitialized()) {
            val type = mediaGroup.type

            for (mediaItem in mediaItems) {
                if (mediaItem is YouTubeMediaItem) {
                    mediaItem.updateContentFlags(getLegacyContentFlags(mediaItem, type))
                }
            }

            val hiddenFlags = ContentFilter.getHiddenFlags(type)

            if (hiddenFlags != 0) {
                // NOTE: The group could be empty after filtering! Fix for that.
                val all: MutableList<MediaItem?>? = if (mediaGroup is YouTubeMediaGroup) ArrayList(mediaItems) else null

                // Remove Shorts and/or Upcoming
                mediaItems.removeAll { mediaItem ->
                    mediaItem != null && (mediaItem.contentFlags and hiddenFlags) != 0
                }

                // Kept, so a change of the filters can show them without a reload (see MediaGroup.getAllMediaItems)
                if (all != null && all.size != mediaItems.size) {
                    (mediaGroup as YouTubeMediaGroup).updateAllMediaItems(all)
                }
            }
        }
    }

    /**
     * What the legacy filters look at in the item, by the type of its row (see MediaItem.getContentFlags): they hide the shorts of
     * Subscriptions, Home, the channels and search, the upcoming videos of Subscriptions and the channels' uploads, the live streams of
     * Subscriptions, and the mixes of any row, by the same settings as the other rows (see MediaGroupOptions). Not the watched videos
     * or the stations: the legacy tiles don't tell a station from a live stream.
     */
    private fun getLegacyContentFlags(mediaItem: MediaItem, type: Int): Int {
        var flags = 0

        if ((
                type == MediaGroup.TYPE_SUBSCRIPTIONS || type == MediaGroup.TYPE_HOME || type == MediaGroup.TYPE_CHANNEL_UPLOADS ||
                    type == MediaGroup.TYPE_CHANNEL || type == MediaGroup.TYPE_SEARCH
                ) && isShort(mediaItem, false)
        ) {
            flags = flags or MediaItem.CONTENT_FLAG_SHORTS
        }

        if ((type == MediaGroup.TYPE_SUBSCRIPTIONS || type == MediaGroup.TYPE_CHANNEL_UPLOADS) && mediaItem.isUpcoming) {
            flags = flags or MediaItem.CONTENT_FLAG_UPCOMING
        }

        if (type == MediaGroup.TYPE_SUBSCRIPTIONS && mediaItem.isLive) {
            flags = flags or MediaItem.CONTENT_FLAG_LIVE
        }

        if (isMix(mediaItem)) {
            flags = flags or MediaItem.CONTENT_FLAG_MIX
        }

        return flags
    }

    /**
     * Whether the item is a short: the one rule of everything that tells the shorts from the videos, the service's and the app's alike.
     * Hide shorts (the items' flags, see BaseMediaGroup.findContentFlags and getLegacyContentFlags), the grids of a feed split by kind
     * (History, Watch later, see BaseMediaGroup.isOnOtherPart), the search of a section, the Videos/Shorts toggle of a playlist, and the
     * card and the player (see Video.from).<br/>
     * Marked as one: by its tile (a shorts badge or style, a reel endpoint, a short's lockup), by the row of shorts it's on, or by
     * YouTube's answer about it (see ShortsProbe). Otherwise by its length, thumbnail and title (see looksLikeShort).
     * @param isLegacyUI the item is a tile of the legacy UI, which marks no short (see MediaGroupOptions.enableLegacyUI)
     */
    fun isShort(mediaItem: MediaItem?, isLegacyUI: Boolean): Boolean = mediaItem != null && (mediaItem.isShorts || looksLikeShort(mediaItem, isLegacyUI))

    /**
     * An item that isn't marked as a short but looks like one (see isShort): the thumbnail of a short, or by its length with a portrait
     * thumbnail, or a hashtag in the title of one of three minutes at most
     */
    private fun looksLikeShort(mediaItem: MediaItem, isLegacyUiEnabled: Boolean): Boolean {
        val title = mediaItem.title ?: return false

        // The thumbnail of a short, whatever its length: YouTube leaves some of a minute or less unmarked, e.g. all five shorts of a
        // Watch later on 2026-12-13 (0:25 and 0:28 among them), whose tiles had only this. In the test files every item of a minute or
        // less with it is a short (10 of 10).
        val imageUrl = mediaItem.cardImageUrl

        if (imageUrl != null && (imageUrl.contains("-AG2CIACgA-") || imageUrl.contains("-oaymwEmCIAFEOAD8quKqQMa8AEB-AHOBYAC"))) {
            return true
        }

        val lowerTitle = title.lowercase(Locale.getDefault())

        val lengthMs = mediaItem.durationMs

        // YT already able to mark shorts shorter than one minute (but not more than that)
        if (!isLegacyUiEnabled && lengthMs > 0L && lengthMs <= 60_000L) {
            return false
        }

        val isShortsLength = lengthMs > 0L && lengthMs <= SHORTS_LEN_MS

        // Over a minute it takes a portrait thumbnail as well: a video of that length isn't a short (e.g. a trailer of 1:12). Not with
        // the legacy UI, which marks no short: its thumbnails of shorts haven't been seen.
        if (isShortsLength && (isLegacyUiEnabled || mediaItem.hasPortraitThumbnail())) {
            return true
        }

        return lengthMs > 0L && lengthMs <= SHORTS_LEN_MAX_MS && lowerTitle.contains("#")
    }

    fun isMix(mediaItem: MediaItem?): Boolean {
        if (mediaItem == null || mediaItem.title == null) {
            return false
        }

        return !mediaItem.isLive && Helpers.hasWords(mediaItem.badgeText) && mediaItem.durationMs <= 0L &&
            (mediaItem.playlistId != null || mediaItem.channelId != null || mediaItem.hasUploads())
    }

    /**
     * Avatar blocking fix
     */
    fun avatarBlockFix(url: String?): String? = url?.replaceFirst("^https://yt3.ggpht.com".toRegex(), "https://yt4.ggpht.com")

    /**
     * Exclude an items like Refresh button etc
     */
    fun isEmpty(item: MediaItem?): Boolean {
        if (item == null) {
            return true
        }

        return listOf(
            item.videoId,
            item.playlistId,
            item.reloadPageKey,
            item.params,
            item.channelId,
            item.searchQuery
        ).all { it == null }
    }

    fun hashCodeAny(item: MediaItem?): Int {
        if (item == null) {
            return -1
        }

        return Helpers.hashCodeAny(
            item.videoId,
            item.playlistId,
            item.reloadPageKey,
            item.params,
            item.channelId
        )
    }

    /**
     * Data: https://www.youtube.com/channel/UCtDjOV5nk982w35AIdVDuNw
     */
    fun extractChannelId(url: Uri?): String? {
        if (url == null) {
            return null
        }

        // https://youtube.com/channel/BLABLA/video
        // Don't Uri directly or you might get UnsupportedOperationException on some urls.
        // https://youtube.com/channel/UCIy_mMwdwbC6GkRSm6gqo6Q
        var channelId = url.getQueryParameter(CHANNEL_KEY)

        if (channelId == null) {
            // https://www.youtube.com/c/IngaMezerya
            channelId = url.getQueryParameter(CHANNEL_ALT_KEY)

            if (channelId != null) {
                channelId = "@$channelId" // add the prefix to quickly distinguish later
            }
        }

        if (channelId == null) {
            // https://www.youtube.com/@IngaMezerya
            val lastPathSegment = url.lastPathSegment

            if (Helpers.startsWith(lastPathSegment, "@")) {
                channelId = lastPathSegment // already contains the prefix
            }
        }

        // GrayJay channel: lbry://@elissaclips#f396490429364e98d5070588aabfd039d0fc93b5
        if (Helpers.equals(url.scheme, "lbry")) {
            channelId = url.authority // @elissaclips
        }

        return channelId
    }

    /**
     * Fix truncated name after '-' sign (exo formats)
     */
    fun exoNameFix(lang: String?): String? {
        if (lang == null) {
            return null
        }

        return lang.replace("-", HYPHEN_SIGN)
    }

    fun isGridChannel(channelId: String?): Boolean {
        // return Helpers.equalsAny(channelId, LIKED_MUSIC_BROWSE_ID, SUBSCRIBED_MUSIC_BROWSE_ID, PLAYED_MUSIC_BROWSE_ID);
        // NOTE: user channel starts with 'UC'
        return channelId != null && channelId.startsWith("FE")
    }

    /**
     * Try to generate a `t` parameter, sent by mobile clients as a query of the player
     * request.
     *
     * Some researches needs to be done to know how this parameter, unique at each request, is
     * generated.
     *
     * @return a 12 characters string to try to reproduce the `t` parameter
     */
    fun generateTParameter(): String = RandomStringFromAlphabetGenerator.generate(12)

    /**
     * NOTE: Unique per video info instance<br/>
     * A nonce is a unique value chosen by an entity in a protocol, and it is used to protect that entity against attacks which fall under the very large umbrella of "replay".
     */
    fun generateCPNParameter(): String = RandomStringFromAlphabetGenerator.generate(16)

    /**
     * New YT implementation of CPN
     */
    fun generateCPNParameter2(): String = RandomStringFromAlphabetGenerator.generate(16, secure = true)

    /**
     * Converts a SABR track description to the app's internal format
     * @param audioTrackId lang/id (4 - original, 2 - descriptive aka audio description)
     * @param isAutoDubbed ai dubbed
     * @param isDefaultAudio track language match app locale
     */
    fun getSabrLanguage(audioTrackId: String?, isAutoDubbed: Boolean, isDefaultAudio: Boolean): String? {
        if (audioTrackId == null) {
            return null
        }

        val langAndId = splitToLangAndId(audioTrackId)
        val lang = langAndId[0]
        val isOriginal = if (langAndId.size == 2) "4" == langAndId[1] else isDefaultAudio
        val isDescriptive = langAndId.size == 2 && "2" == langAndId[1]
        // original, descriptive, dubbed, dubbed-auto, secondary
        val acont = if (isAutoDubbed) {
            "dubbed-auto"
        } else if (isOriginal) {
            "original"
        } else if (isDescriptive) {
            "descriptive"
        } else {
            "dubbed"
        }

        return String.format("%s (%s)", exoNameFix(lang), acont)
    }

    /**
     * Splits an audio track id into its language and id parts.<br/>
     * Id: 4 - original, 2 - descriptive aka audio description
     *
     * @param audioTrackId e.g. "de-DE.10"
     * @return array of [lang, id], e.g. ["de-DE", "10"]
     */
    private fun splitToLangAndId(audioTrackId: String): Array<String> = audioTrackId.split("\\.".toRegex()).toTypedArray() // de-DE.10 -> ["de-DE", "10"]

    /**
     * Returns the first element of [splitToLangAndId]
     */
    fun extractLang(audioTrackId: String): String = splitToLangAndId(audioTrackId)[0]

    /**
     * The language of a video's original audio track, e.g. "ru" of "ru.4" (see [getSabrLanguage]). Null for a dub's, an audio
     * description's, or an id without its kind.
     */
    fun getOriginalAudioLang(audioTrackId: String?): String? {
        if (audioTrackId == null) {
            return null
        }

        val langAndId = splitToLangAndId(audioTrackId)

        return if (langAndId.size == 2 && "4" == langAndId[1]) langAndId[0] else null
    }

    /**
     * Whether two language codes are of one language, whatever their regions or scripts: "en" and "en-GB", "pt-BR" and "pt"
     */
    fun isSameLanguage(languageCode1: String?, languageCode2: String?): Boolean {
        if (languageCode1 == null || languageCode2 == null) {
            return false
        }

        return toPrimaryLanguage(languageCode1).equals(toPrimaryLanguage(languageCode2), ignoreCase = true)
    }

    /**
     * "en" of "en-GB" or "en_GB"
     */
    private fun toPrimaryLanguage(languageCode: String): String = languageCode.split("[-_]".toRegex())[0]
}
