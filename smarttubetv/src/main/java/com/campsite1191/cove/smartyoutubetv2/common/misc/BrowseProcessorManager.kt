package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup

class BrowseProcessorManager(context: Context?, onItemReady: BrowseProcessor.OnItemReady) : BrowseProcessor {
    private val mProcessors: ArrayList<BrowseProcessor> = ArrayList()

    /**
     * Only changes cards, never removes one: what hides a video is known before its card is shown (see HiddenVideoResolver)
     */
    init {
        mProcessors.add(DeArrowProcessor(context!!, onItemReady))
        mProcessors.add(UnlocalizedTitleProcessor(context!!, onItemReady))
    }

    override fun process(videoGroup: VideoGroup?) {
        for (processor in mProcessors) {
            processor.process(videoGroup)
        }
    }

    override fun dispose() {
        for (processor in mProcessors) {
            processor.dispose()
        }
    }
}
