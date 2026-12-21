package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.fragment.app.Fragment
import com.campsite1191.cove.media.mediaserviceinterfaces.CommentsService
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.NotificationsService
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.interfaces.Presenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.service.SidebarService
import com.campsite1191.cove.smartyoutubetv2.common.app.views.BrowseView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelUploadsView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SearchView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.ShownVideoFilter
import com.campsite1191.cove.smartyoutubetv2.common.misc.TickleManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SearchData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import java.lang.ref.WeakReference
import java.util.Collections

abstract class BasePresenter<T>(context: Context?) : Presenter<T> {
    private var viewRef = WeakReference<T>(null)
    private var activityRef = WeakReference<Activity>(null)
    private var applicationContextRef = WeakReference<Context>(null)

    override var view: T?
        get() {
            val view = viewRef.get()
            return if (checkView(view)) view else null
        }
        set(value) {
            if (checkView(value)) {
                viewRef = WeakReference(value)
            }
        }

    override var context: Context?
        get() {
            var activity: Activity? = null

            val viewActivity = getViewActivity(viewRef.get())

            // Trying to find localized context.
            // First, try the view that belongs to this presenter.
            // Second, try the activity that presenter called (could be destroyed).
            if (viewActivity != null) {
                activity = viewActivity
            } else if (activityRef.get() != null) {
                activity = activityRef.get()
            }

            // In case view was disposed like SplashView does
            // Fallback to non-localized ApplicationContext if others fail
            return if (Utils.checkActivity(activity)) activity else applicationContextRef.get()
        }
        set(value) {
            if (value == null) {
                return
            }

            // Localization fix: prefer Activity context
            if (value is Activity && Utils.checkActivity(value)) {
                activityRef = WeakReference(value)
            }

            // In case view was disposed like SplashView does
            applicationContextRef = WeakReference(value.applicationContext)
        }

    init {
        this.context = context
    }

    override fun onViewInitialized() {
        enableSync()
    }

    /**
     * The view is destroyed after another one took its place, e.g. the activity of another skin started before the old one
     * was gone (see Skins): its end isn't the presenter's, which already serves the new one
     */
    fun isReplacedView(view: Any?): Boolean {
        val current = viewRef.get()
        return current != null && current !== view
    }

    override fun onViewDestroyed() {
        // Multiple views with same presenter fix?
        // View stays in RAM after has been destroyed. Is it a bug?
        //mView = new WeakReference<>(null);
        //mActivity = new WeakReference<>(null);
    }

    override fun onViewPaused() {
        // NOP
    }

    override fun onViewResumed() {
        if (canViewBeSynced()) {
            // NOTE: don't place cleanup in the onViewResumed!!! This could cause errors when view is resumed.
            if (syncItem(Playlist.instance().getChangedItems())) {
                Playlist.instance().onNewSession()
            }
        }

        // What the filters hide or mark may have changed while the screen was away (e.g. a video watched, a channel blocked or a word
        // hidden from a menu, a setting): the cards of every screen follow, before the screen is drawn
        if (canViewBeSynced() || view is PlaybackView) {
            onFiltersApplied(ShownVideoFilter.apply(context))
        }

        //showBootDialogs();
    }

    override fun onFinish() {
        if (getSearchData().tempBackgroundModeClass == javaClass &&
            getPlaybackPresenter().isRunningInBackground()
        ) {
            getViewManager().startView(PlaybackView::class.java)
        }
    }

    /**
     * The filters were applied again to the cards of every screen (see ShownVideoFilter): e.g. the ones shown again get what the
     * screen adds to its cards
     * @param groups the groups of the cards
     */
    @JvmSuppressWildcards
    open fun onFiltersApplied(groups: List<VideoGroup>) {
        // NOP
    }

    fun removeItem(item: Video) {
        removeItem(Collections.singletonList(item), VideoGroup.ACTION_REMOVE)
    }

    protected fun removeItemAuthor(item: Video) {
        removeItem(Collections.singletonList(item), VideoGroup.ACTION_REMOVE_AUTHOR)
    }

    private fun removeItem(items: List<Video>, action: Int) {
        if (items.isEmpty()) {
            return
        }

        val removedGroup = VideoGroup.from(items)
        removedGroup.setAction(action)

        updateView(removedGroup, view)
    }

    fun syncItem(item: Video): Boolean = syncItem(Collections.singletonList(item))

    fun syncItem(items: List<Video>): Boolean {
        if (items.isEmpty()) {
            return false
        }

        val syncGroup = VideoGroup.from(items)
        syncGroup.setAction(VideoGroup.ACTION_SYNC)

        return updateView(syncGroup, view)
    }

    private fun canViewBeSynced(): Boolean {
        val view = view
        return view is BrowseView ||
            view is ChannelView ||
            view is ChannelUploadsView ||
            view is SearchView
    }

    private fun updateView(group: VideoGroup, view: T?): Boolean {
        when (view) {
            is BrowseView -> {
                view.updateSection(group)
            }
            is ChannelView -> {
                view.update(group)
            }
            is ChannelUploadsView -> {
                view.update(group)
            }
            is SearchView -> {
                view.updateSearch(group)
            }
            is PlaybackView -> {
                view.updateSuggestions(group)
            }
            else -> {
                return false
            }
        }

        return true
    }

    private fun enableSync() {
        if (this is PlaybackPresenter) {
            Playlist.instance().onNewSession()
        }
    }

    protected fun getMainUIData(): MainUIData = MainUIData.instance(context)

    protected fun getGeneralData(): GeneralData = GeneralData.instance(context)

    protected fun getSearchData(): SearchData = SearchData.instance(context)

    protected fun getSidebarService(): SidebarService = SidebarService.instance(requireContext())

    protected fun getCommentsService(): CommentsService = YouTubeServiceManager.instance().getCommentsService()

    protected fun getContentService(): ContentService = YouTubeServiceManager.instance().getContentService()

    protected fun getSignInService(): SignInService = YouTubeServiceManager.instance().getSignInService()

    protected fun getNotificationsService(): NotificationsService = YouTubeServiceManager.instance().getNotificationsService()

    protected fun getMediaItemService(): MediaItemService = YouTubeServiceManager.instance().getMediaItemService()

    protected fun getServiceManager(): MediaServiceManager = MediaServiceManager.instance()

    protected fun getViewManager(): ViewManager = ViewManager.instance(requireContext())

    protected fun getTickleManager(): TickleManager = TickleManager.instance()

    protected fun getPlaybackPresenter(): PlaybackPresenter = PlaybackPresenter.instance(requireContext())

    protected fun getPlayerTweaksData(): PlayerTweaksData = PlayerTweaksData.instance(requireContext())

    /**
     * The presenters' context is an application one when no activity is alive: the instances that need an activity still
     * get one from it, as the Java code did with its platform type.
     */
    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    private companion object {
        /**
         * Check that view's activity is alive
         */
        fun <T> checkView(view: T?): Boolean {
            val activity = getViewActivity(view)
            return Utils.checkActivity(activity)
        }

        @Suppress("DEPRECATION")
        fun <T> getViewActivity(view: T?): Activity? {
            var activity: Activity? = null

            when (view) {
                is Fragment -> activity = view.activity // regular fragment
                is android.app.Fragment -> activity = view.activity // dialog fragment
                is Activity -> activity = view // splash view
                is View -> {
                    val context = view.context
                    if (context is Activity) {
                        activity = context
                    }
                }
            }

            return activity
        }
    }
}
