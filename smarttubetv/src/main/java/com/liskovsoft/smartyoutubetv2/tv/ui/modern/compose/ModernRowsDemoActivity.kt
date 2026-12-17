package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.leanback.widget.SinglePresenterSelector
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse.ModernComposeRowsSection
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernCardPresenter

/**
 * Preview of the Compose rows section (shelves + modern video cards) on the `compose-modern` branch.
 */
class ModernRowsDemoActivity : LeanbackActivity() {
    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ModernColorScheme.apply(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val presenter = object : VideoGroupPresenter {
            override fun onVideoItemSelected(item: Video?) = Unit
            override fun onVideoItemClicked(item: Video?) = Unit
            override fun onVideoItemLongClicked(item: Video?) = Unit
            override fun onScrollEnd(item: Video?) = Unit
            override fun hasPendingActions(): Boolean = false
        }
        val section = ModernComposeRowsSection(this, presenter, SinglePresenterSelector(ModernCardPresenter()))

        val root = FrameLayout(this)
        val params = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        params.topMargin = resources.getDimensionPixelSize(R.dimen.modern_first_shelf_y)
        root.addView(section, params)
        setContentView(root)

        section.update(shelf("Recommended", 1, listOf(
            video("0N1_0SUGlDQ", "Plants vs Zombies Music Video", "Plants vs. Zombies • 37M views • 17 years ago", "2:46", 35f),
            video("dMH0bHeiRNg", "Evolution of Dance", "judsonaurora • 22M views • 19 years ago", "6:08", 0f),
            video("jNQXAC9IVRw", "Me at the zoo", "jawed • 388M views • 20 years ago", "0:19", 0f),
        )))
        section.update(shelf("Pop Music", 2, listOf(
            video("fJ9rUzIMcZQ", "Queen – Bohemian Rhapsody", "Queen Official • 1.9B views • 14 years ago", "5:59", 0f),
            video("2vjPBrBU-TM", "Sia – Chandelier", "Sia • 2.6B views • 11 years ago", "3:52", 0f),
        )))
        section.focusContent()
    }

    private fun shelf(title: String, id: Int, videos: List<Video>): VideoGroup {
        val group = VideoGroup.from(videos)
        group.setTitle(title)
        group.setId(id)
        return group
    }

    private fun video(id: String, title: String, meta: String, badge: String, watched: Float): Video {
        val video = Video()
        video.videoId = id
        video.title = title
        video.secondTitle = meta
        video.badge = badge
        video.cardImageUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        video.percentWatched = watched
        return video
    }
}
