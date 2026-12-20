package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.AppDialogView
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import java.util.ArrayList
import java.util.HashSet

class AppDialogPresenter(context: Context?) : BasePresenter<AppDialogView>(context), SettingsRows {
    private val mHandler = Handler(Looper.getMainLooper())
    private val mCloseDialog = Runnable { closeDialog() }
    private val mOnStart: MutableSet<Runnable> = HashSet()
    private val mOnFinish: MutableSet<Runnable> = HashSet()
    private var mTitle: CharSequence? = null
    private var mTimeoutMs = 0L
    private var mIsTransparent = false
    private var mIsOverlay = false
    private var mCategories: MutableList<OptionCategory> = ArrayList()
    private var mIsExpandable = true
    private var mId = 0
    private var mTitlePrefix: CharSequence? = null
    private var mTitlePath: CharSequence? = null
    private var mIsNestedTitlesEnabled = false
    private var mFocusedItem: OptionItem? = null
    private var mIsReplace = false
    private var mIsPage = false
    private var mFocusedItemMatcher: ItemMatcher? = null

    /**
     * A row of a dialog built by someone else, e.g. a setting the settings search opens
     */
    fun interface ItemMatcher {
        fun matches(category: OptionCategory, item: OptionItem): Boolean
    }

    private var mBackupTitle: CharSequence? = null
    private var mBackupCategories: MutableList<OptionCategory>? = null
    private var mBackupId = 0
    private var mBackupIsTransparent = false
    private var mBackupIsOverlay = false
    private var mBackupIsExpandable = false
    private var mBackupTitlePrefix: CharSequence? = null
    private var mBackupTitlePath: CharSequence? = null
    private var mBackupIsNestedTitlesEnabled = false
    private var mBackupFocusedItem: OptionItem? = null
    private var mBackupIsReplace = false
    private var mBackupIsPage = false

    /**
     * Builds the next dialog again (see setRebuild), and the shown one's
     */
    private var mRebuild: Runnable? = null
    private var mBackupRebuild: Runnable? = null

    /**
     * While a rebuild runs unseen: the dialog it builds is kept here instead of shown (see onSettingsSynced)
     */
    private var mIsCapturing = false
    private var mCaptured: List<OptionCategory>? = null

    /**
     * Called when user pressed back button.
     */
    override fun onFinish() {
        super.onFinish()
        Utils.runMyCallbacks(mOnFinish)
        clear()
    }

    private fun clear() {
        mTimeoutMs = 0
        mHandler.removeCallbacks(mCloseDialog)
        resetData()
        mBackupCategories = null // Mem leak fix (UiOption callback holds PlaybackActivity)
        mBackupFocusedItem = null // Same
        mBackupRebuild = null // Same
        mOnStart.clear()
        mOnFinish.clear()
        mFocusedItemMatcher = null
    }

    /**
     * Doubled items fix / Empty dialog fix (multiple overlapped dialogs)
     */
    private fun backupData() {
        mBackupCategories = mCategories
        mBackupTitle = mTitle
        mBackupId = mId
        mBackupIsExpandable = mIsExpandable
        mBackupIsTransparent = mIsTransparent
        mBackupIsOverlay = mIsOverlay
        mBackupTitlePrefix = mTitlePrefix
        mBackupTitlePath = mTitlePath
        mBackupIsNestedTitlesEnabled = mIsNestedTitlesEnabled
        mBackupFocusedItem = mFocusedItem
        mBackupIsReplace = mIsReplace
        mBackupIsPage = mIsPage
        mBackupRebuild = mRebuild
    }

    private fun resetData() {
        mCategories = ArrayList()
        mIsExpandable = true
        mIsTransparent = false
        mIsOverlay = false
        mId = 0
        mTitle = null
        mFocusedItem = null
        mIsReplace = false
        mIsPage = false
        mRebuild = null
    }

    override fun onViewInitialized() {
        view!!.show(
            mBackupCategories!!, mBackupTitle!!, mBackupIsExpandable, mBackupIsTransparent, mBackupIsOverlay, mBackupId
        )
        Utils.runMyCallbacks(mOnStart)
    }

    /**
     * Called after [onFinish]
     */
    override fun onViewDestroyed() {
        super.onViewDestroyed()
        clear()
    }

    fun showDialog() {
        showDialog(null, null)
    }

    fun showDialog(dialogTitle: CharSequence?) {
        showDialog(dialogTitle, null)
    }

    fun showDialog(onFinish: Runnable?) {
        showDialog(null, onFinish)
    }

    /**
     * The rows of the panel, then the panel shown (see SettingsPanel)
     */
    fun showPanel(dialogTitle: CharSequence?, panel: SettingsPanel, onFinish: Runnable?) {
        panel.appendRows(this)
        showDialog(dialogTitle, onFinish)
    }

    fun showDialog(dialogTitle: CharSequence?, onFinish: Runnable?) {
        if (mIsCapturing) {
            // Built again unseen: its rows only (see onSettingsSynced). Neither shown nor its onFinish kept.
            mCaptured = mCategories
            resetData()
            return
        }

        // Shown: the row the matcher was set for (after the capture above, which leaves it to the dialog it was set for)
        val matcher = mFocusedItemMatcher
        if (mFocusedItem == null && matcher != null) {
            mFocusedItem = findItem(mCategories, matcher)
        }

        // Of this dialog only
        mFocusedItemMatcher = null

        mTitle = dialogTitle
        if (onFinish != null) {
            mOnFinish.add(onFinish)
        }

        backupData() // overlapped dialog fix
        resetData() // prepare to new call

        if (view != null) {
            onViewInitialized()
        }

        getViewManager().startView(AppDialogView::class.java, true)

        setupTimeout()
    }

    /**
     * The next dialog is titled "<prefix> - <title>", e.g. "Player - Video" for the Video card of the Player settings.
     * Null stops it.
     */
    var titlePrefix: CharSequence?
        get() = mBackupTitlePrefix
        set(prefix) {
            mTitlePrefix = prefix
        }

    /**
     * Where the next dialog is opened from, e.g. "Settings - Player - General" for the Misc options card: a page shows it before
     * its own title (see ModernDialogPageView). Null for none.
     */
    var titlePath: CharSequence?
        get() = mBackupTitlePath
        set(path) {
            mTitlePath = path
        }

    /**
     * The lists opened inside the next dialog are titled "<parent> - <title>", e.g. "General - Playback mode".
     * The rows that open them keep their own title.
     */
    fun enableNestedTitles(enable: Boolean) {
        mIsNestedTitlesEnabled = enable
    }

    /**
     * The row of the next dialog that has the focus when it opens, instead of the first one: e.g. the one opened last,
     * when the dialog is opened again after it. Of the items appended to it.
     */
    override fun setFocusedItem(item: OptionItem?) {
        mFocusedItem = item
    }

    /**
     * The row of the next dialog that has the focus when it opens: the first item it matches, of the ones appended to it.
     * For a dialog built by someone else (e.g. a setting the settings search opens), whose items are made when it's shown.
     */
    fun setFocusedItemMatcher(matcher: ItemMatcher?) {
        mFocusedItemMatcher = matcher
    }

    /**
     * Forgets what was appended for a dialog that wasn't shown (e.g. a panel that failed while the settings search looked it
     * through): the next dialog starts empty
     */
    fun clearPending() {
        resetData()
        mFocusedItemMatcher = null
    }

    /**
     * Of the dialog shown: null for the first row
     */
    val focusedItem: OptionItem?
        get() = mBackupFocusedItem

    /**
     * What builds the next dialog (a settings card's action that does nothing else, see SettingsItem.setRebuildable): while the
     * dialog is shown, settings changed under it are shown in it (see onSettingsSynced). Null for a dialog that can't be built
     * again unseen.
     */
    fun setRebuild(rebuild: Runnable?) {
        mRebuild = rebuild
    }

    private fun refreshFromSettings() {
        val rebuild = mBackupRebuild

        if (rebuild == null || mBackupCategories == null || mIsCapturing || !isDialogShown()) {
            return
        }

        val fresh = buildUnseen(rebuild)

        if (fresh != null && copyStates(fresh, mBackupCategories!!) && view != null) {
            view!!.refreshStates()
        }
    }

    /**
     * The rows the rebuild makes, nothing shown: the dialog shown stays as it is, with its callbacks
     */
    @VisibleForTesting
    fun buildUnseen(rebuild: Runnable): List<OptionCategory>? {
        mIsCapturing = true

        try {
            rebuild.run()
            return mCaptured
        } finally {
            mIsCapturing = false

            // It threw, or returned without a dialog: its rows aren't left for the next dialog
            if (mCaptured == null) {
                resetData()
            }

            mCaptured = null
        }
    }

    /**
     * Of the dialog shown (see setRebuild): what opens it again, null when it can't be
     */
    val rebuild: Runnable?
        get() = mBackupRebuild

    /**
     * The next dialog takes the place of the lists shown, the ones Back goes to included, instead of opening over them:
     * e.g. a list built again after a change in it. Of a list (not of a single category opened right away).
     */
    fun enableReplace(enable: Boolean) {
        mIsReplace = enable
    }

    /**
     * Of the dialog shown
     */
    val isReplaceEnabled: Boolean
        get() = mBackupIsReplace

    /**
     * The next dialog opens as a page in a skin that has them (see ModernDialogPageView), not as its side panel: e.g. a page
     * opened again as it was, after another screen was over it (a dialog doesn't stay under one, see
     * AppDialogActivity.onUserLeaveHint). The settings' own cards ask the page themselves (see ModernDialogActivity.requestPage).
     * Of a dialog that opens a screen: one shown in the dialog that's there is shown as that one is.
     */
    fun enablePage(enable: Boolean) {
        mIsPage = enable
    }

    /**
     * Of the dialog shown, see [enablePage]
     */
    fun isPageEnabled(): Boolean = mBackupIsPage

    /**
     * The dialog shown is a page (see ModernDialogPageView), not a side panel
     */
    fun isPage(): Boolean {
        val view = view

        return view != null && view.isPage
    }

    /**
     * Of the dialog shown: its rows
     */
    @VisibleForTesting
    fun getCategories(): List<OptionCategory>? = mBackupCategories

    /**
     * Of the dialog shown, see [titlePath]
     */
    val isNestedTitlesEnabled: Boolean
        get() = mBackupIsNestedTitlesEnabled

    fun closeDialog() {
        view?.finish()
    }

    fun goBack() {
        view?.goBack()
    }

    fun clearBackstack() {
        view?.clearBackstack()
    }

    fun isDialogShown(): Boolean {
        // Also check that current dialog almost closed (new view start is pending from a menu item)
        // Hmm. Maybe current dialog is pending. Check that view is null.
        // Also check that we aren't started the same view (nested dialog).
        val view = view

        return (view != null && isVisible(view) && !view.isPaused) ||
            getViewManager().isViewPending(AppDialogView::class.java)
    }

    /**
     * A side panel is a fragment: ViewManager tells by its lifecycle. A page is a view, which ViewManager doesn't know (see
     * ModernDialogPageView): it says so itself. Not counted, a page was shown only while its screen was pending, and what
     * opens over it once it's loaded (e.g. the releases of Release notes) was dropped without a word.
     */
    private fun isVisible(view: AppDialogView): Boolean =
        getViewManager().isVisible(view) || (view.isPage && view.isShown())

    /**
     * The list of the category is shown, on top (see AppDialogView#isListShown)
     */
    fun isListShown(category: OptionCategory?): Boolean {
        val view = view

        return category != null && view != null && isDialogShown() && view.isListShown(category)
    }

    fun isCommentsDialogShown(): Boolean = isDialogShown() && isTypeComments()

    override fun appendCategory(category: OptionCategory) {
        mCategories.add(category)
    }

    fun showDialogMessage(dialogTitle: String?, onClose: Runnable?, timeoutMs: Int) {
        showDialog(dialogTitle, onClose)

        Handler(Looper.getMainLooper()).postDelayed({
            view?.finish()
        }, timeoutMs.toLong())
    }

    fun setCloseTimeoutMs(timeoutMs: Long) {
        mTimeoutMs = timeoutMs
    }

    fun setOnStart(onStart: Runnable?) {
        Utils.addMyCallback(mOnStart, onStart)
    }

    fun setOnFinish(onFinish: Runnable?) {
        Utils.addMyCallback(mOnFinish, onFinish)
    }

    fun enableTransparent(enable: Boolean) {
        mIsTransparent = enable
    }

    /**
     * Close the dialog on movements keys
     */
    fun enableOverlay(enable: Boolean) {
        mIsOverlay = enable
    }

    fun isTransparent(): Boolean = view != null && view!!.isTransparent

    fun isOverlay(): Boolean = view != null && view!!.isOverlay

    fun isComments(): Boolean {
        if (mBackupCategories == null || mBackupCategories!!.isEmpty()) {
            return false
        }

        val optionCategory = mBackupCategories!![0]

        return optionCategory.type == OptionCategory.TYPE_COMMENTS
    }

    /**
     * Show a category contents instead of title if a single category has been added
     */
    fun enableExpandable(enable: Boolean) {
        mIsExpandable = enable
    }

    fun setId(id: Int) {
        mId = id
    }

    val id: Int
        get() = if (view != null) view!!.viewId else mId

    fun isEmpty(): Boolean = mCategories.isEmpty()

    private fun setupTimeout() {
        mHandler.removeCallbacks(mCloseDialog)

        if (mTimeoutMs > 0) {
            mHandler.postDelayed(mCloseDialog, mTimeoutMs)
        }
    }

    private fun isTypeComments(): Boolean {
        if (mBackupCategories == null) {
            return false
        }

        var isComments = false

        for (category in mBackupCategories!!) {
            if (category.type == OptionCategory.TYPE_COMMENTS) {
                isComments = true
                break
            }
        }

        return isComments
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        private var sInstance: AppDialogPresenter? = null

        @JvmStatic
        fun instance(context: Context?): AppDialogPresenter {
            val current = sInstance ?: AppDialogPresenter(context).also { sInstance = it }

            current.context = context

            return current
        }

        /**
         * @return the first item it matches, null for none
         */
        @JvmStatic
        fun findItem(categories: List<OptionCategory>, matcher: ItemMatcher): OptionItem? {
            for (category in categories) {
                val options = category.options ?: continue

                for (item in options) {
                    if (matcher.matches(category, item)) {
                        return item
                    }
                }
            }

            return null
        }

        /**
         * The storage sync changed saved settings (see StorageSync.applyWrites). A dialog built from a settings card shows the states
         * they had when it opened: the card's dialog is built again, unseen, and the shown rows take the states of the new rows of the
         * same category and title, in place (the focus and the scroll don't move). Other dialogs are left as they are.
         */
        @JvmStatic
        fun onSettingsSynced() {
            sInstance?.refreshFromSettings()
        }

        /**
         * Each shown item takes the state of the new one in the same place: the same category title and item title (both lists are
         * built by the same code, so in the same order). Returns true when a state changed.
         */
        @JvmStatic
        @VisibleForTesting
        fun copyStates(from: List<OptionCategory>, to: List<OptionCategory>): Boolean {
            var isChanged = false

            var i = 0
            while (i < to.size && i < from.size) {
                val shown = to[i]
                val built = from[i]

                val shownOptions = shown.options
                val builtOptions = built.options
                if (shownOptions != null && builtOptions != null && shownOptions.size == builtOptions.size &&
                    sameText(shown.title, built.title)
                ) {
                    for (j in shownOptions.indices) {
                        val shownItem = shownOptions[j]
                        val builtItem = builtOptions[j]

                        if (sameText(shownItem.getTitle(), builtItem.getTitle()) &&
                            shownItem.isSelected() != builtItem.isSelected()
                        ) {
                            shownItem.setSelected(builtItem.isSelected())
                            isChanged = true
                        }
                    }
                }

                i++
            }

            return isChanged
        }

        private fun sameText(a: CharSequence?, b: CharSequence?): Boolean =
            if (a == null) b == null else b != null && a.toString() == b.toString()
    }
}
