package com.campsite1191.cove.manager

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.VideoGroup
import java.util.WeakHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gives a group that lost its videos to Hide content its next pages until it has enough cards to fill the screen.<br></br>
 * A group collects its pages (see VideoGroup.from), so its size is all its cards.
 */
@Singleton
class GroupFiller @Inject constructor(private val mDispatcher: CoroutineDispatcher) {
    // Group -> the pages it got while it was short
    private val mPages: MutableMap<VideoGroup, Int> = WeakHashMap()

    fun interface Continuation {
        fun continueGroup(group: VideoGroup): Flow<MediaGroup>
    }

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
    fun fill(groups: List<VideoGroup>, minSize: Int, continuation: Continuation): Flow<List<VideoGroup>> {
        return flow {
            // The longest the groups are held back: the rest comes after they're shown
            withContext(mDispatcher) {
                withTimeoutOrNull(MAX_HOLD_MS) {
                    coroutineScope {
                        groups.map { group -> async { fill(group, minSize, continuation) } }.awaitAll()
                    }
                }
            }

            emit(groups)
        }
    }

    private suspend fun fill(group: VideoGroup, minSize: Int, continuation: Continuation) {
        if (!shouldContinue(group, minSize)) {
            return
        }

        try {
            continuation.continueGroup(group).collect { mediaGroup ->
                fill(VideoGroup.from(group, mediaGroup), minSize, continuation)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // A failed page doesn't hold the group back (the old onErrorComplete)
        }
    }

    companion object {
        // Hide content might hide every video of an endless feed (e.g. Home)
        const val MAX_PAGES = 5

        // The longest the groups are held back, e.g. on a slow network. They get the rest after they're shown.
        const val MAX_HOLD_MS = 5_000L
    }
}
