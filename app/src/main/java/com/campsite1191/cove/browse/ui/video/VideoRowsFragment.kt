package com.campsite1191.cove.browse.ui.video

import android.os.Bundle
import androidx.annotation.Nullable
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter

class VideoRowsFragment : MultipleRowsFragment() {
    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter())
        }
    }

    override fun getMainPresenter(): VideoGroupPresenter {
        return BrowseEntryPoint.from(context)
    }

    override fun setExpand(expand: Boolean) {
        // force expand by default
        super.setExpand(true)
    }
}
