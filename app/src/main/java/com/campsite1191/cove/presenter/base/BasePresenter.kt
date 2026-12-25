package com.campsite1191.cove.presenter.base

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.fragment.app.Fragment
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.SearchDataEntryPoint
import com.campsite1191.cove.di.ShownVideoFilterEntryPoint
import com.campsite1191.cove.di.SidebarServiceEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.TickleManager
import com.campsite1191.cove.media.mediaserviceinterfaces.CommentsService
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.NotificationsService
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.presenter.interfaces.Presenter
import com.campsite1191.cove.presenter.service.SidebarService
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.ChannelUploadsView
import com.campsite1191.cove.view.ChannelView
import com.campsite1191.cove.view.HostActivityView
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SearchView
import com.campsite1191.cove.view.ViewManager
import java.lang.ref.WeakReference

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
        // mView = new WeakReference<>(null);
        // mActivity = new WeakReference<>(null);
    }

    override fun onViewPaused() {
        // NOP
    }

    override fun onViewResumed() {
        if (canViewBeSynced()) {
            // NOTE: don't place cleanup in the onViewResumed!!! This could cause errors when view is resumed.
            if (syncItem(Playlist.instance.changedItems)) {
                Playlist.instance.onNewSession()
            }
        }

        // What the filters hide or mark may have changed while the screen was away (e.g. a video watched, a channel blocked or a word
        // hidden from a menu, a setting): the cards of every screen follow, before the screen is drawn
        if (canViewBeSynced() || view is PlaybackView) {
            onFiltersApplied(context?.let { ShownVideoFilterEntryPoint.from(it).apply() } ?: emptyList())
        }

        // showBootDialogs();
    }

    override fun onFinish() {
        if (searchData.tempBackgroundModeClass == javaClass &&
            playbackPresenter.isRunningInBackground()
        ) {
            viewManager.startView(PlaybackView::class.java)
        }
    }

    /**
     * The filters were applied again to the cards of every screen (see ShownVideoFilter): e.g. the ones shown again get what the
     * screen adds to its cards
     * @param groups the groups of the cards
     */
    open fun onFiltersApplied(groups: List<VideoGroup>) {
        // NOP
    }

    fun removeItem(item: Video) {
        removeItem(listOf(item), VideoGroup.ACTION_REMOVE)
    }

    protected fun removeItemAuthor(item: Video) {
        removeItem(listOf(item), VideoGroup.ACTION_REMOVE_AUTHOR)
    }

    private fun removeItem(items: List<Video>, action: Int) {
        if (items.isEmpty()) {
            return
        }

        val removedGroup = VideoGroup.from(items)
        removedGroup.action = action

        updateView(removedGroup, view)
    }

    fun syncItem(item: Video): Boolean = syncItem(listOf(item))

    fun syncItem(items: List<Video>): Boolean {
        if (items.isEmpty()) {
            return false
        }

        val syncGroup = VideoGroup.from(items)
        syncGroup.action = VideoGroup.ACTION_SYNC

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
            Playlist.instance.onNewSession()
        }
    }

    protected open val mainUIData: MainUIData get() = MainUIDataEntryPoint.from(context)

    protected open val generalData: GeneralData get() = GeneralDataEntryPoint.from(context)

    protected open val searchData: SearchData get() = SearchDataEntryPoint.from(context)

    protected open val sidebarService: SidebarService get() = SidebarServiceEntryPoint.from(requireContext())

    protected open val commentsService: CommentsService get() = YouTubeServiceManager.instance.commentsService

    protected open val contentService: ContentService get() = YouTubeServiceManager.instance.contentService

    protected open val signInService: SignInService get() = YouTubeServiceManager.instance.signInService

    protected open val notificationsService: NotificationsService get() = YouTubeServiceManager.instance.notificationsService

    protected open val mediaItemService: MediaItemService get() = YouTubeServiceManager.instance.mediaItemService

    protected open val serviceManager: MediaServiceManager get() = MediaServiceEntryPoint.from(context)

    protected open val viewManager: ViewManager get() = ViewManagerEntryPoint.from(requireContext())

    protected open val tickleManager: TickleManager get() = TickleManager.instance

    protected open val playbackPresenter: PlaybackPresenter get() = PlaybackEntryPoint.from(requireContext())

    protected open val playerTweaksData: PlayerTweaksData get() = PlayerTweaksDataEntryPoint.from(requireContext())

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
                is HostActivityView -> activity = view.hostActivity

                is Fragment -> activity = view.activity

                // regular fragment
                is android.app.Fragment -> activity = view.activity

                // dialog fragment
                is Activity -> activity = view

                // splash view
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
