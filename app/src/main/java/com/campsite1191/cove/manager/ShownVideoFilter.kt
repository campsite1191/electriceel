package com.campsite1191.cove.manager

import android.content.Context
import android.util.Log

import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.di.HiddenVideoResolverEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint

import kotlinx.coroutines.Job
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe

/**
 * Applies the filters of now again to the cards already shown, in every row and on every screen (see VideoGroup.refilter), so a change
 * of what they hide or mark shows at once, without a reload: a video watched in the player (#193), a channel blocked or a word hidden
 * from a card's menu, a setting changed (#194). The hidden cards show again in their place, and so do the rows that showed none.<br/>
 * The groups made before a filter that needs a lookup was turned on get their videos looked up, and the filters are applied again
 * once they're known (see HiddenVideoResolver.resolveShown).
 */
class ShownVideoFilter {
    fun interface Applier {
        /**
         * Applies the filters again to the cards of every screen
         * @param kept a video left as it is (see VideoGroup.refilter)
         * @return the groups of the cards
         */
        fun apply(kept: Video?): List<VideoGroup>
    }

    companion object {
        private const val TAG = "ShownVideoFilter"
        private var sApplier: Applier? = null
        private var sLookupAction: Job? = null

        /**
         * The cards are the screens' (see VideoGroupObjectAdapter.refilterAll). Set when the app starts.
         */
        @JvmStatic
        fun setApplier(applier: Applier) {
            sApplier = applier
        }

        /**
         * On the main thread, e.g. when a screen is back from the player, a menu or the settings (see BasePresenter.onViewResumed)
         * @return the groups of the cards
         */
        @JvmStatic
        fun apply(context: Context?): List<VideoGroup> {
            val applier = sApplier

            // No context before the app is initialized (GlobalPreferences)
            if (applier == null || context == null) {
                return ArrayList()
            }

            val groups = applier.apply(getKeptVideo(context))

            lookUpIfNeeded(context, groups)

            return groups
        }

        /**
         * The video the player still plays without its screen (in the background, picture-in-picture): it stays on its card, as the
         * player may take the next one from its row (see SuggestionsController.findNextSectionVideo). None once the player is closed:
         * its engine is released before the screen behind it is back (see PlaybackFragment.onFinish).
         */
        private fun getKeptVideo(context: Context): Video? {
            val playback = PlaybackEntryPoint.from(context)

            return if (playback.isEngineInitialized()) playback.getVideo() else null
        }

        /**
         * The groups whose filters need a lookup they didn't have when they were made (e.g. AiSList turned on for the section), and the
         * ones that showed hidden cards again: the service's hidden ones weren't looked up (e.g. the shorts of Home with Hide Shorts)
         */
        private fun lookUpIfNeeded(context: Context?, groups: List<VideoGroup>) {
            val needed = ArrayList<VideoGroup>()

            for (group in groups) {
                val lookups = group.getLookups()

                // Unknown (e.g. a group made of a list of cards): no filter looks at it
                if (lookups == -1) {
                    continue
                }

                val now = HiddenVideoResolverEntryPoint.from(context).getLookups(group)

                if ((now and lookups.inv()) != 0 || group.isShownAgain()) {
                    // Not looked up again while it's looked up, nor after
                    group.setLookups(lookups or now)
                    needed.add(group)
                }
            }

            if (needed.isEmpty()) {
                return
            }

            Log.d(TAG, String.format("Looking up the videos of %s groups for the filters", needed.size))

            sLookupAction = HiddenVideoResolverEntryPoint.from(context).resolveShown(needed).subscribe(
                { apply(context) },
                { error -> Log.e(TAG, String.format("Can't look up the videos shown: %s", error.message)) }
            )
        }
    }
}
