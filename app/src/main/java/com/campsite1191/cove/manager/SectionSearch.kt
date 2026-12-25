package com.campsite1191.cove.manager

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.Video

/**
 * Search inside a section of the account, History (#187), Subscriptions or My videos (#197): the section is read a page at a time, and its
 * videos are matched here by their title and their channel's name, as the videos of a playlist are (see PlaylistSearch). YouTube's own
 * search of History isn't used: it left out videos whose title has the word (e.g. "'tis the season" for "season", every time) and found
 * others that don't. The others have none.<br/>
 * The pages read are kept for the next search of the same section: it matches them at once and reads on from where the last one stopped.
 */
class SectionSearch {
    private val videos = ArrayList<Video>()
    private val searchTexts = ArrayList<String>()

    // The last page read, the next one is read from it. Null before the first.
    private var lastPage: MediaGroup? = null
    private var hasLoadedAllPages = false

    /**
     * The next page of the section, in its order. The section is all read after its last page (one without a next page).
     */
    fun addPage(page: MediaGroup?) {
        if (page == null) {
            hasLoadedAllPages = true
            return
        }

        val items = page.mediaItems

        if (items != null) {
            for (item in items) {
                val video = if (item != null) Video.from(item) else null

                // Without a video, a card has nothing to play (e.g. a deleted one)
                if (video == null || video.videoId == null) {
                    continue
                }

                videos.add(video)
                searchTexts.add(PlaylistSearch.getSearchText(video))
            }
        }

        lastPage = page
        hasLoadedAllPages = page.nextPageKey == null
    }

    /**
     * No more pages can be read (e.g. the next one came back empty)
     */
    fun setComplete() {
        hasLoadedAllPages = true
    }

    fun isComplete(): Boolean = hasLoadedAllPages

    /**
     * The page the next one is read from, null before the first
     */
    val lastPageValue: MediaGroup? get() = lastPage

    /**
     * The videos read so far
     */
    fun size(): Int = videos.size

    /**
     * @param queryWords see PlaylistSearch.getQueryWords
     * @param from the first of the videos read to look at, e.g. the first of the page just read
     * @return the videos the query finds among them, in the section's order
     */
    fun find(queryWords: List<String>, from: Int): List<Video> {
        val result = ArrayList<Video>()

        for (i in maxOf(0, from) until videos.size) {
            if (PlaylistSearch.matches(searchTexts[i], queryWords)) {
                result.add(videos[i])
            }
        }

        return result
    }
}
