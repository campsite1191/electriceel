package com.campsite1191.cove.smartyoutubetv2.common.misc

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup

import java.util.ArrayList
import java.util.WeakHashMap
import java.util.concurrent.TimeUnit

import io.reactivex.Completable
import io.reactivex.Observable
import io.reactivex.Scheduler
import io.reactivex.android.schedulers.AndroidSchedulers

/**
 * Gives a group that lost its videos to Hide content its next pages until it has enough cards to fill the screen.<br></br>
 * A group collects its pages (see VideoGroup.from), so its size is all its cards.
 */
class GroupFiller(private val mScheduler: Scheduler) {
    // Group -> the pages it got while it was short
    private val mPages: MutableMap<VideoGroup, Int> = WeakHashMap()

    fun interface Continuation {
        fun continueGroup(group: VideoGroup): Observable<MediaGroup>
    }

    constructor() : this(AndroidSchedulers.mainThread())

    /**
     * Counts the page when the group needs it
     */
    fun shouldContinue(group: VideoGroup?, minSize: Int): Boolean {
        if (group == null || group.getMediaGroup() == null) {
            return false
        }

        if (group.getSize() >= minSize) {
            return false
        }

        val pages = mPages[group]
        val pageCount = pages ?: 0

        if (pageCount >= MAX_PAGES) {
            return false
        }

        mPages[group] = pageCount + 1

        return true
    }

    /**
     * Emits the groups once the short ones have their next pages, so a row is shown complete rather than with a few cards
     * that get the rest after a pause. The groups are filled in parallel and emitted in their order.<br></br>
     * A failed or slow page doesn't hold the groups back: they're shown with the cards they have.
     */
    fun fill(groups: List<VideoGroup>, minSize: Int, continuation: Continuation): Observable<List<VideoGroup>> {
        return Observable.defer {
            val fills = ArrayList<Completable>()

            for (group in groups) {
                fills.add(fill(group, minSize, continuation))
            }

            Completable.merge(fills)
                .timeout(MAX_HOLD_MS, TimeUnit.MILLISECONDS, mScheduler)
                .onErrorComplete()
                .andThen(Observable.just(groups))
        }
    }

    private fun fill(group: VideoGroup, minSize: Int, continuation: Continuation): Completable {
        if (!shouldContinue(group, minSize)) {
            return Completable.complete()
        }

        return continuation.continueGroup(group)
            .concatMapCompletable { mediaGroup -> fill(VideoGroup.from(group, mediaGroup), minSize, continuation) }
            .onErrorComplete()
    }

    companion object {
        // Hide content might hide every video of an endless feed (e.g. Home)
        const val MAX_PAGES = 5
        // The longest the groups are held back, e.g. on a slow network. They get the rest after they're shown.
        const val MAX_HOLD_MS = 5_000L
    }
}
