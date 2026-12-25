package com.campsite1191.cove.browse.launchers

import android.os.Bundle
import com.campsite1191.cove.manager.MotherActivity
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.presenter.BrowsePresenter
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PlaylistsLauncherActivity : MotherActivity() {
    @JvmField @Inject var browsePresenterBacking: BrowsePresenter? = null
    private val browsePresenter: BrowsePresenter get() = requireNotNull(browsePresenterBacking)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        browsePresenter.selectSection(MediaGroup.TYPE_USER_PLAYLISTS)

        finish()
    }
}
