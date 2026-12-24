package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.model.VideoGroup
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Makes the card processors of one screen: each screen keeps its own item-ready callback and requests in flight,
 * disposed with the screen (see create). One instance for the app, as the settings the processors read are the app's.
 */
@Singleton
class BrowseProcessorManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deArrowProcessor: DeArrowProcessor
) {
    /**
     * The processing of one screen: it holds that screen's callback and requests in flight, disposed with the screen.
     */
    fun create(onItemReady: BrowseProcessor.OnItemReady): BrowseProcessor {
        // Only changes cards, never removes one: what hides a video is known before its card is shown (see HiddenVideoResolver)
        val processors = ArrayList<BrowseProcessor>()

        processors.add(deArrowProcessor.create(onItemReady))
        processors.add(UnlocalizedTitleProcessor(context, onItemReady))

        return Session(processors)
    }

    private class Session(private val processors: List<BrowseProcessor>) : BrowseProcessor {
        override fun process(videoGroup: VideoGroup?) {
            for (processor in processors) {
                processor.process(videoGroup)
            }
        }

        override fun dispose() {
            for (processor in processors) {
                processor.dispose()
            }
        }
    }
}
