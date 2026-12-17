package com.liskovsoft.leanbackassistant.media

import androidx.tvprovider.media.tv.TvContractCompat
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper
import com.liskovsoft.leanbackassistant.media.ClipService.GroupCallback
import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager

final class Playlist(
    val name: String,
    initialClips: List<Clip>?,
    val playlistId: String,
    private val callback: GroupCallback?,
    val isDefault: Boolean
) {
    private val description = "playlist description"
    private val videoUri = "dsf"
    private val bgImage = "asdf"
    private val title = "playlist title"
    private var cachedClips: List<Clip>? = initialClips
    private var channelPublished = false

    var publishedId: Long = -1
        set(value) {
            channelPublished = true
            field = value
        }

    var channelKey: String? = null
    var programsKey: String? = null
    var playlistUrl: String? = null
    var logoResId: Int = -1

    constructor(name: String, playlistId: String, callback: GroupCallback?) :
        this(name, playlistId, callback, false)

    constructor(name: String, playlistId: String, callback: GroupCallback?, isDefault: Boolean) :
        this(name, emptyList(), playlistId, callback, isDefault)

    val clips: List<Clip>?
        get() {
            val current = cachedClips
            if (current.isNullOrEmpty()) {
                cachedClips = createClips()
            }

            return cachedClips
        }

    val isChannelPublished: Boolean
        get() = channelPublished

    fun setIsPublished(channelPublished: Boolean) {
        this.channelPublished = channelPublished
    }

    override fun toString(): String {
        return "Playlist { mName = '$name' mDescription = '$description' mVideoUri = '$videoUri' mBgImage = '$bgImage' mTitle = '$title' mList = '$cachedClips' mId = '$playlistId' mChannelPublished$isChannelPublished'"
    }

    fun getPublishedClipsIds(): String {
        val result = StringBuilder()

        cachedClips?.forEach { clip ->
            val programId = clip.programId

            if (programId == -1L) { // not published
                return@forEach
            }

            if (result.length == 0) {
                result.append(programId)
            } else {
                result.append(DELIM)
                result.append(programId)
            }
        }

        return result.toString()
    }

    fun restoreClipsIds(clipsIds: String?) {
        val clips = cachedClips

        if (clipsIds != null && clips != null) {
            val ids = parseClipIds(clipsIds)
            for (i in ids.indices) {
                if (clips.size > i) { // avoid index of bound exception
                    clips[i].programId = ids[i]
                }
            }
        }
    }

    private fun createClips(): List<Clip>? {
        val callback = callback ?: return null

        val contentService = YouTubeServiceManager.instance().contentService
        val selectedGroup = callback.call(contentService)

        if (selectedGroup != null) {
            val mediaItems = selectedGroup.mediaItems

            if (mediaItems != null && mediaItems.isNotEmpty()) {
                for (i in 0 until 3) {
                    if (mediaItems.size >= MIN_PLAYLIST_SIZE) {
                        break
                    }

                    val mediaGroup = contentService.continueGroup(selectedGroup)
                    val nextItems = mediaGroup?.mediaItems ?: break
                    mediaItems.addAll(nextItems)
                }

                // Fix duplicated items inside ATV channels???
                Helpers.removeDuplicates(mediaItems)

                return convertToClips(mediaItems)
            }

            return ArrayList()
        }

        return null
    }

    @Suppress("RestrictedApi")
    private fun convertToClips(videos: List<MediaItem>?): List<Clip>? {
        if (videos != null) {
            val clips = ArrayList<Clip>()

            for (v in videos) {
                if (v == null) {
                    continue
                }

                clips.add(
                    Clip(
                        v.title,
                        Helpers.toString(v.secondTitle),
                        v.durationMs,
                        v.backgroundImageUrl,
                        WidescreenThumbnail.of(v.cardImageUrl),
                        ServiceHelper.videoIdToFullUrl(v.videoId),
                        null,
                        false,
                        v.isLive,
                        null,
                        v.id.toString(),
                        null,
                        TvContractCompat.PreviewProgramColumns.ASPECT_RATIO_16_9
                    )
                )
            }

            return clips
        }

        return null
    }

    companion object {
        private const val DELIM = ","
        private const val MIN_PLAYLIST_SIZE = 40

        private fun parseClipIds(clipsIds: String?): List<Long> {
            val result = ArrayList<Long>()

            if (!clipsIds.isNullOrEmpty()) {
                for (id in clipsIds.split(DELIM)) {
                    result.add(id.toLong())
                }
            }

            return result
        }
    }
}
