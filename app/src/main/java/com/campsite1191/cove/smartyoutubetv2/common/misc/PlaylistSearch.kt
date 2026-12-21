package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.text.TextUtils
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import java.text.Normalizer
import java.util.regex.Pattern

/**
 * Search inside a playlist (see ChannelUploadsPresenter). YouTube has none: the playlist is read whole and its videos are matched
 * here, by their title and their channel's name.<br></br>
 * Each word of the query is in one of them, anywhere in a word ("craft" finds "Minecraft"), without case or accents ("cafe" finds
 * "Café"). Words are letters and digits (see KeywordFilter.getWords): "AC/DC" is "ac dc".
 */
class PlaylistSearch private constructor() {
    /**
     * The videos of a playlist read whole, each with what the words of a query are matched in (see [getSearchText]). They're in
     * one group, the whole playlist, also while they're the results of a search: playback goes on with the next video of the playlist,
     * not with the next result (see SuggestionsController.findNextSectionVideo).
     */
    class Videos(playlist: MediaGroup?, title: String?) {
        private val mVideos: MutableList<Video> = ArrayList()
        private val mSearchTexts: MutableList<String> = ArrayList()
        private val mGroup: VideoGroup

        init {
            val items = playlist?.mediaItems

            if (items != null) {
                for (item in items) {
                    val video = if (item != null) Video.from(item) else null

                    // Without a video, a card has nothing to play (e.g. a deleted one)
                    if (video == null || video.videoId == null) {
                        continue
                    }

                    mVideos.add(video)
                    mSearchTexts.add(PlaylistSearch.getSearchText(video))
                }
            }

            // A list of its own: a video taken out of the group (e.g. by its card, see VideoGroupObjectAdapter) stays here until remove
            mGroup = VideoGroup.from(ArrayList(mVideos))
            mGroup.setTitle(title)
            // As the playlist opened as a channel (see ChannelUploadsPresenter)
            mGroup.setType(MediaGroup.TYPE_CHANNEL_UPLOADS)
        }

        /**
         * @return the videos the query finds, in the playlist's order
         */
        fun find(queryWords: List<String>): List<Video> {
            val result = mutableListOf<Video>()

            for (i in mVideos.indices) {
                if (PlaylistSearch.matches(mSearchTexts[i], queryWords)) {
                    result.add(mVideos[i])
                }
            }

            return result
        }

        /**
         * The whole playlist, the group of its videos
         */
        fun getGroup(): VideoGroup {
            return mGroup
        }

        /**
         * The video was taken out of the playlist (e.g. Remove from playlist): it's found no more, and doesn't play next
         */
        fun remove(videoId: String?) {
            if (videoId == null) {
                return
            }

            for (i in mVideos.size - 1 downTo 0) {
                val video = mVideos[i]

                if (videoId == video.videoId) {
                    mVideos.removeAt(i)
                    mSearchTexts.removeAt(i)
                    mGroup.remove(video)
                }
            }
        }

        fun size(): Int {
            return mVideos.size
        }
    }

    companion object {
        private val MARKS = Pattern.compile("\\p{Mn}+")

        // Mixes are endless: YouTube makes up their videos as they play (e.g. "RDMM", "RD" + a video id). The player tells them the same way.
        private const val MIX_PREFIX = "RD"

        // Liked music is read its own way (see ChannelUploadsPresenter.update), not as a playlist opened as a channel
        private val LIKED_MUSIC = Video.PLAYLIST_LIKED_MUSIC

        /**
         * @return the playlist that can be searched, or null: none, a mix or Liked music
         */
        @JvmStatic
        fun getSearchablePlaylistId(item: Video?): String? {
            val playlistId = item?.findPlaylistId()

            if (playlistId.isNullOrEmpty() || playlistId.startsWith(MIX_PREFIX) || LIKED_MUSIC == playlistId) {
                return null
            }

            return playlistId
        }

        /**
         * @return the words of the query as they're matched, once each. Empty without words.
         */
        @JvmStatic
        fun getQueryWords(query: CharSequence?): List<String> {
            val words = linkedSetOf<String>()

            for (word in KeywordFilter.getWords(query)) {
                val folded = fold(word)

                if (folded.isNotEmpty()) {
                    words.add(folded)
                }
            }

            return ArrayList(words)
        }

        /**
         * @return what the query words are matched in: the title and the channel's name of the video, as the words of the query are
         */
        @JvmStatic
        fun getSearchText(video: Video?): String {
            if (video == null) {
                return ""
            }

            val words = mutableListOf<String>()

            for (text in arrayOf(video.getTitle(), video.getAuthor())) {
                for (word in KeywordFilter.getWords(text)) {
                    words.add(fold(word))
                }
            }

            return TextUtils.join(" ", words)
        }

        /**
         * @param searchText see [getSearchText]
         * @param queryWords see [getQueryWords]
         * @return every word of the query is in the text. Never without words.
         */
        @JvmStatic
        fun matches(searchText: String?, queryWords: List<String>?): Boolean {
            if (searchText == null || queryWords == null || queryWords.isEmpty()) {
                return false
            }

            for (word in queryWords) {
                // Never across two words: the query's have no space
                if (!searchText.contains(word)) {
                    return false
                }
            }

            return true
        }

        /**
         * The videos a search found, as a group to look up what hides some of them before they're shown (see HiddenVideoResolver): the
         * results only, not the thousands of videos of the playlist
         * @param type the group's, as the cards' (e.g. MediaGroup.TYPE_WATCH_LATER in its section): the filters are of its section
         */
        @JvmStatic
        fun toMediaGroup(videos: List<Video>, type: Int): MediaGroup {
            val group = YouTubeMediaGroup(type)
            val items = mutableListOf<MediaItem>()

            for (video in videos) {
                val mediaItem = video.mediaItem

                if (mediaItem != null) {
                    items.add(mediaItem)
                }
            }

            group.setMediaItems(items)

            return group
        }

        /**
         * A word of KeywordFilter.getWords without its accents: "café" is "cafe". The marks of other scripts go too, the same way in the
         * query and in the text, so they still match.
         */
        private fun fold(word: String?): String {
            if (word.isNullOrEmpty()) {
                return ""
            }

            val withoutMarks = MARKS.matcher(Normalizer.normalize(word, Normalizer.Form.NFD)).replaceAll("")

            return Normalizer.normalize(withoutMarks, Normalizer.Form.NFC)
        }
    }
}
