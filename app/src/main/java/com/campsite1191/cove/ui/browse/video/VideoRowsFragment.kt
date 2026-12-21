package com.campsite1191.cove.ui.browse.video

import android.os.Bundle
import androidx.annotation.Nullable
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter

class VideoRowsFragment : MultipleRowsFragment() {
    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter())
        }
    }

    override fun getMainPresenter(): VideoGroupPresenter {
        return BrowsePresenter.instance(context)
    }

    override fun setExpand(expand: Boolean) {
        // force expand by default
        super.setExpand(true)
    }
}
