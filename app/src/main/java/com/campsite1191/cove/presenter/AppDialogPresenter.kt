package com.campsite1191.cove.presenter

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.VisibleForTesting
import androidx.core.view.isVisible
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.AppDialogView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppDialogPresenter @Inject constructor(
    @ApplicationContext context: Context
) : BasePresenter<AppDialogView>(context),
    SettingsRows {
    private val handler = Handler.createAsync(Looper.getMainLooper())
    private val closeDialogValue: Runnable = { closeDialog() }
    private val onStartValue: MutableSet<Runnable> = HashSet()
    private val onFinishValue: MutableSet<Runnable> = HashSet()
    private var titleValue: CharSequence? = null
    private var timeoutMsValue = 0L
    private var isTransparentValue = false
    private var isOverlayValue = false
    private var categoriesValue: MutableList<OptionCategory> = ArrayList()
    private var isExpandable = true
    private var idValue = 0
    private var titlePrefixValue: CharSequence? = null
    private var titlePathValue: CharSequence? = null
    private var isNestedTitlesEnabledValue = false
    private var focusedItemValue: OptionItem? = null
    private var isReplace = false
    private var isPageValue = false
    private var focusedItemMatcher: ItemMatcher? = null

    /**
     * A row of a dialog built by someone else, e.g. a setting the settings search opens
     */
    fun interface ItemMatcher {
        fun matches(category: OptionCategory, item: OptionItem): Boolean
    }

    private var backupTitle: CharSequence? = null
    private var backupCategories: MutableList<OptionCategory>? = null
    private var backupId = 0
    private var backupIsTransparent = false
    private var backupIsOverlay = false
    private var backupIsExpandable = false
    private var backupTitlePrefix: CharSequence? = null
    private var backupTitlePath: CharSequence? = null
    private var backupIsNestedTitlesEnabled = false
    private var backupFocusedItem: OptionItem? = null
    private var backupIsReplace = false
    private var backupIsPage = false

    /**
     * Builds the next dialog again (see setRebuild), and the shown one's
     */
    private var rebuildValue: Runnable? = null
    private var backupRebuild: Runnable? = null

    /**
     * While a rebuild runs unseen: the dialog it builds is kept here instead of shown (see onSettingsSynced)
     */
    private var isCapturing = false
    private var captured: List<OptionCategory>? = null

    /**
     * Called when user pressed back button.
     */
    override fun onFinish() {
        super.onFinish()
        Utils.runMyCallbacks(onFinishValue)
        clear()
    }

    private fun clear() {
        timeoutMsValue = 0
        handler.removeCallbacks(closeDialogValue)
        resetData()
        backupCategories = null // Mem leak fix (UiOption callback holds PlaybackActivity)
        backupFocusedItem = null // Same
        backupRebuild = null // Same
        onStartValue.clear()
        onFinishValue.clear()
        focusedItemMatcher = null
    }

    /**
     * Doubled items fix / Empty dialog fix (multiple overlapped dialogs)
     */
    private fun backupData() {
        backupCategories = categoriesValue
        backupTitle = titleValue
        backupId = idValue
        backupIsExpandable = isExpandable
        backupIsTransparent = isTransparentValue
        backupIsOverlay = isOverlayValue
        backupTitlePrefix = titlePrefixValue
        backupTitlePath = titlePathValue
        backupIsNestedTitlesEnabled = isNestedTitlesEnabledValue
        backupFocusedItem = focusedItemValue
        backupIsReplace = isReplace
        backupIsPage = isPageValue
        backupRebuild = rebuildValue
    }

    private fun resetData() {
        categoriesValue = ArrayList()
        isExpandable = true
        isTransparentValue = false
        isOverlayValue = false
        idValue = 0
        titleValue = null
        focusedItemValue = null
        isReplace = false
        isPageValue = false
        rebuildValue = null
    }

    override fun onViewInitialized() {
        requireNotNull(view).show(
            requireNotNull(backupCategories),
            dialogTitleForView(),
            backupIsExpandable,
            backupIsTransparent,
            backupIsOverlay,
            backupId
        )
        Utils.runMyCallbacks(onStartValue)
    }

    private fun dialogTitleForView(): CharSequence {
        backupTitle?.let { return it }

        for (category in backupCategories.orEmpty()) {
            category.title?.takeIf { it.isNotBlank() }?.let { return it }
        }

        return ""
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
        if (isCapturing) {
            // Built again unseen: its rows only (see onSettingsSynced). Neither shown nor its onFinish kept.
            captured = categoriesValue
            resetData()
            return
        }

        // Shown: the row the matcher was set for (after the capture above, which leaves it to the dialog it was set for)
        val matcher = focusedItemMatcher
        if (focusedItemValue == null && matcher != null) {
            focusedItemValue = findItem(categoriesValue, matcher)
        }

        // Of this dialog only
        focusedItemMatcher = null

        titleValue = dialogTitle
        if (onFinish != null) {
            onFinishValue.add(onFinish)
        }

        backupData() // overlapped dialog fix
        resetData() // prepare to new call

        if (view != null) {
            onViewInitialized()
        }

        viewManager.startView(AppDialogView::class.java, true)

        setupTimeout()
    }

    /**
     * The next dialog is titled "<prefix> - <title>", e.g. "Player - Video" for the Video card of the Player settings.
     * Null stops it.
     */
    var titlePrefix: CharSequence?
        get() = backupTitlePrefix
        set(prefix) {
            titlePrefixValue = prefix
        }

    /**
     * Where the next dialog is opened from, e.g. "Settings - Player - General" for the Misc options card: a page shows it before
     * its own title (see DialogPageView). Null for none.
     */
    var titlePath: CharSequence?
        get() = backupTitlePath
        set(path) {
            titlePathValue = path
        }

    /**
     * The lists opened inside the next dialog are titled "<parent> - <title>", e.g. "General - Playback mode".
     * The rows that open them keep their own title.
     */
    fun enableNestedTitles(enable: Boolean) {
        isNestedTitlesEnabledValue = enable
    }

    /**
     * The row of the next dialog that has the focus when it opens, instead of the first one: e.g. the one opened last,
     * when the dialog is opened again after it. Of the items appended to it.
     */
    override fun focusItem(item: OptionItem?) {
        focusedItemValue = item
    }

    /**
     * The row of the next dialog that has the focus when it opens: the first item it matches, of the ones appended to it.
     * For a dialog built by someone else (e.g. a setting the settings search opens), whose items are made when it's shown.
     */
    fun updateFocusedItemMatcher(matcher: ItemMatcher?) {
        focusedItemMatcher = matcher
    }

    /**
     * Forgets what was appended for a dialog that wasn't shown (e.g. a panel that failed while the settings search looked it
     * through): the next dialog starts empty
     */
    fun clearPending() {
        resetData()
        focusedItemMatcher = null
    }

    /**
     * Of the dialog shown: null for the first row
     */
    val focusedItem: OptionItem?
        get() = backupFocusedItem

    /**
     * What builds the next dialog (a settings card's action that does nothing else, see SettingsItem.setRebuildable): while the
     * dialog is shown, settings changed under it are shown in it (see onSettingsSynced). Null for a dialog that can't be built
     * again unseen.
     */
    fun updateRebuild(rebuild: Runnable?) {
        rebuildValue = rebuild
    }

    private fun refreshFromSettings() {
        val rebuild = backupRebuild

        if (rebuild == null || backupCategories == null || isCapturing || !isDialogShown()) {
            return
        }

        val fresh = buildUnseen(rebuild)

        if (fresh != null && copyStates(fresh, requireNotNull(backupCategories)) && view != null) {
            requireNotNull(view).refreshStates()
        }
    }

    /**
     * The rows the rebuild makes, nothing shown: the dialog shown stays as it is, with its callbacks
     */
    @VisibleForTesting
    fun buildUnseen(rebuild: Runnable): List<OptionCategory>? {
        isCapturing = true

        try {
            rebuild.run()
            return captured
        } finally {
            isCapturing = false

            // It threw, or returned without a dialog: its rows aren't left for the next dialog
            if (captured == null) {
                resetData()
            }

            captured = null
        }
    }

    /**
     * Of the dialog shown (see setRebuild): what opens it again, null when it can't be
     */
    val rebuild: Runnable?
        get() = backupRebuild

    /**
     * The next dialog takes the place of the lists shown, the ones Back goes to included, instead of opening over them:
     * e.g. a list built again after a change in it. Of a list (not of a single category opened right away).
     */
    fun enableReplace(enable: Boolean) {
        isReplace = enable
    }

    /**
     * Of the dialog shown
     */
    val isReplaceEnabled: Boolean
        get() = backupIsReplace

    /**
     * The next dialog opens as a page in a skin that has them (see DialogPageView), not as its side panel: e.g. a page
     * opened again as it was, after another screen was over it (a dialog doesn't stay under one, see
     * AppDialogActivity.onUserLeaveHint). The settings' own cards ask the page themselves (see DialogActivity.requestPage).
     * Of a dialog that opens a screen: one shown in the dialog that's there is shown as that one is.
     */
    fun enablePage(enable: Boolean) {
        isPageValue = enable
    }

    /**
     * Of the dialog shown, see [enablePage]
     */
    fun isPageEnabled(): Boolean = backupIsPage

    /**
     * The dialog shown is a page (see DialogPageView), not a side panel
     */
    fun isPage(): Boolean {
        val view = view

        return view != null && view.isPage
    }

    /**
     * Of the dialog shown: its rows
     */
    @VisibleForTesting
    val categories: List<OptionCategory>? get() = backupCategories

    /**
     * Of the dialog shown, see [titlePath]
     */
    val isNestedTitlesEnabled: Boolean
        get() = backupIsNestedTitlesEnabled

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
            viewManager.isViewPending(AppDialogView::class.java)
    }

    /**
     * A side panel is a fragment: ViewManager tells by its lifecycle. A page is a view, which ViewManager doesn't know (see
     * DialogPageView): it says so itself. Not counted, a page was shown only while its screen was pending, and what
     * opens over it once it's loaded (e.g. the releases of Release notes) was dropped without a word.
     */
    private fun isVisible(view: AppDialogView): Boolean = viewManager.isVisible(view) || (view.isPage && view.isShown())

    /**
     * The list of the category is shown, on top (see AppDialogView#isListShown)
     */
    fun isListShown(category: OptionCategory?): Boolean {
        val view = view

        return category != null && view != null && isDialogShown() && view.isListShown(category)
    }

    fun isCommentsDialogShown(): Boolean = isDialogShown() && isTypeComments()

    override fun appendCategory(category: OptionCategory) {
        categoriesValue.add(category)
    }

    fun showDialogMessage(dialogTitle: String?, onClose: Runnable?, timeoutMs: Int) {
        showDialog(dialogTitle, onClose)

        Handler.createAsync(Looper.getMainLooper()).postDelayed({
            view?.finish()
        }, timeoutMs.toLong())
    }

    fun updateCloseTimeoutMs(timeoutMs: Long) {
        timeoutMsValue = timeoutMs
    }

    fun updateOnStart(onStart: Runnable?) {
        Utils.addMyCallback(onStartValue, onStart)
    }

    fun updateOnFinish(onFinish: Runnable?) {
        Utils.addMyCallback(onFinishValue, onFinish)
    }

    fun enableTransparent(enable: Boolean) {
        isTransparentValue = enable
    }

    /**
     * Close the dialog on movements keys
     */
    fun enableOverlay(enable: Boolean) {
        isOverlayValue = enable
    }

    fun isTransparent(): Boolean = view != null && requireNotNull(view).isTransparent

    fun isOverlay(): Boolean = view != null && requireNotNull(view).isOverlay

    fun isComments(): Boolean {
        if (backupCategories == null || requireNotNull(backupCategories).isEmpty()) {
            return false
        }

        val optionCategory = requireNotNull(backupCategories)[0]

        return optionCategory.type == OptionCategory.TYPE_COMMENTS
    }

    /**
     * Show a category contents instead of title if a single category has been added
     */
    fun enableExpandable(enable: Boolean) {
        isExpandable = enable
    }

    fun updateId(id: Int) {
        idValue = id
    }

    val id: Int
        get() = if (view != null) requireNotNull(view).viewId else idValue

    fun isEmpty(): Boolean = categoriesValue.isEmpty()

    private fun setupTimeout() {
        handler.removeCallbacks(closeDialogValue)

        if (timeoutMsValue > 0) {
            handler.postDelayed(closeDialogValue, timeoutMsValue)
        }
    }

    private fun isTypeComments(): Boolean {
        if (backupCategories == null) {
            return false
        }

        var isComments = false

        for (category in requireNotNull(backupCategories)) {
            if (category.type == OptionCategory.TYPE_COMMENTS) {
                isComments = true
                break
            }
        }

        return isComments
    }

    companion object {
        /**
         * @return the first item it matches, null for none
         */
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
        fun onSettingsSynced(presenter: AppDialogPresenter) {
            presenter.refreshFromSettings()
        }

        /**
         * Each shown item takes the state of the new one in the same place: the same category title and item title (both lists are
         * built by the same code, so in the same order). Returns true when a state changed.
         */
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

                        if (sameText(shownItem.titleProp, builtItem.titleProp) &&
                            shownItem.isSelected() != builtItem.isSelected()
                        ) {
                            shownItem.updateSelected(builtItem.isSelected())
                            isChanged = true
                        }
                    }
                }

                i++
            }

            return isChanged
        }

        private fun sameText(a: CharSequence?, b: CharSequence?): Boolean = if (a == null) b == null else b != null && a.toString() == b.toString()
    }
}
