package com.campsite1191.cove.browse.ui.channel

import android.os.Bundle
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.presenter.ChannelHeaderPresenter.ChannelHeaderCallback
import com.campsite1191.cove.presenter.ChannelPresenter
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.view.ChannelView
import com.campsite1191.cove.manager.CrashRestorer
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.browse.ui.video.MultipleRowsFragment
import com.campsite1191.cove.ui.mod.leanback.misc.ProgressBarManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ChannelFragment : MultipleRowsFragment(), ChannelView {
    @Inject lateinit var mainUIData: MainUIData
    @Inject lateinit var channelPresenter: ChannelPresenter
    private lateinit var progressBarManager: ProgressBarManager
    private var isFragmentCreated = false
    private lateinit var crashRestorer: CrashRestorer

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(null) // Real restore takes place in the presenter

        val context = context ?: return

        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true
        channelPresenter.view = this

        progressBarManager = ProgressBarManager()
        if (mainUIData.isChannelSearchBarEnabled) {
            addHeader(object : ChannelHeaderCallback() {
                override fun onSearchSettingsClicked() {
                    channelPresenter.onSearchSettingsClicked()
                }

                override fun onSearchSubmit(query: String?): Boolean {
                    return channelPresenter.onSearchSubmit(query)
                }

                override fun getChannelTitle(): String? {
                    val channel = channelPresenter.getChannel()
                        ?: return if (Helpers.startsWith(channelPresenter.getChannelId(), "@")) channelPresenter.getChannelId() else null

                    val author = channel.getAuthor()
                    val title = channel.getTitle()
                    val subs = channel.subscriberCount

                    return Helpers.toString(YouTubeHelper.createInfo(Helpers.firstNonNull(author, title), subs))
                }
            })
        }
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)

        // Called when the activity is paused
        crashRestorer.persistHeaderIndex(outState, position)
    }

    override fun onActivityCreated(@Nullable savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        val activity = activity ?: return

        // Don't move to onCreateView
        progressBarManager.setRootView(activity.findViewById<ViewGroup>(android.R.id.content).rootView as ViewGroup)

        channelPresenter.onViewInitialized()

        // Restore state after crash
        crashRestorer.restoreHeader { idx, _ ->
            setPosition(idx)
        }
        crashRestorer.restorePlayback()
    }

    override fun getMainPresenter(): VideoGroupPresenter {
        return channelPresenter
    }

    override fun onDestroy() {
        super.onDestroy()
        // The activity of another skin may have taken its place already (see Skins)
        if (!channelPresenter.isReplacedView(this)) {
            channelPresenter.onViewDestroyed()
        }
    }

    fun onFinish() {
        channelPresenter.onFinish()
    }

    override fun onResume() {
        super.onResume()

        if (!isFragmentCreated) {
            channelPresenter.onViewResumed()
        }

        isFragmentCreated = false
    }

    override fun showProgressBar(show: Boolean) {
        if (show) {
            progressBarManager.show()
        } else {
            progressBarManager.hide()
        }
    }
}
