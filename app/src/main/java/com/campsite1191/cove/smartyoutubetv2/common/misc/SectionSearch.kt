package com.campsite1191.cove.smartyoutubetv2.common.misc

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video

import java.util.ArrayList

/**
 * Search inside a section of the account, History (#187), Subscriptions or My videos (#197): the section is read a page at a time, and its
 * videos are matched here by their title and their channel's name, as the videos of a playlist are (see PlaylistSearch). YouTube's own
 * search of History isn't used: it left out videos whose title has the word (e.g. "'tis the season" for "season", every time) and found
 * others that don't. The others have none.<br/>
 * The pages read are kept for the next search of the same section: it matches them at once and reads on from where the last one stopped.
 */
class SectionSearch {
    private val mVideos = ArrayList<Video>()
    private val mSearchTexts = ArrayList<String>()
    // The last page read, the next one is read from it. Null before the first.
    private var mLastPage: MediaGroup? = null
    private var mIsComplete = false

    /**
     * The next page of the section, in its order. The section is all read after its last page (one without a next page).
     */
    fun addPage(page: MediaGroup?) {
        if (page == null) {
            mIsComplete = true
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

                mVideos.add(video)
                mSearchTexts.add(PlaylistSearch.getSearchText(video))
            }
        }

        mLastPage = page
        mIsComplete = page.nextPageKey == null
    }

    /**
     * No more pages can be read (e.g. the next one came back empty)
     */
    fun setComplete() {
        mIsComplete = true
    }

    fun isComplete(): Boolean = mIsComplete

    /**
     * The page the next one is read from, null before the first
     */
    fun getLastPage(): MediaGroup? = mLastPage

    /**
     * The videos read so far
     */
    fun size(): Int = mVideos.size

    /**
     * @param queryWords see PlaylistSearch.getQueryWords
     * @param from the first of the videos read to look at, e.g. the first of the page just read
     * @return the videos the query finds among them, in the section's order
     */
    fun find(queryWords: List<String>, from: Int): List<Video> {
        val result = ArrayList<Video>()

        for (i in maxOf(0, from) until mVideos.size) {
            if (PlaylistSearch.matches(mSearchTexts[i], queryWords)) {
                result.add(mVideos[i])
            }
        }

        return result
    }
}
