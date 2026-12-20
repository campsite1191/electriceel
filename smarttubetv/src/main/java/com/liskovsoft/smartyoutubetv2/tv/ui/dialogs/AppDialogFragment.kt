package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs

import android.app.Fragment
import android.app.FragmentManager
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.leanback.preference.LeanbackPreferenceFragment
import androidx.leanback.preference.LeanbackSettingsFragment
import androidx.preference.DialogPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragment
import androidx.preference.PreferenceScreen
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.ChatPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.ChatPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.CommentsPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.CommentsPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.RadioListPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.ReorderListPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.ReorderListPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.StringListPreference
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.StringListPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackListPreferenceDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.lang.ref.WeakReference
import java.util.ArrayList

@Suppress("DEPRECATION")
class AppDialogFragment : LeanbackSettingsFragment(), AppDialogView {
    private lateinit var presenter: AppDialogPresenter
    private lateinit var manager: AppPreferenceManager
    /**
     * The lists built (the one shown and the ones Back goes to): their states follow a settings change (see refreshStates)
     */
    private val builtLists = ArrayList<WeakReference<AppPreferenceFragment>>()
    private var isTransparent = false
    private var isOverlay = false
    private var isPaused = false
    private var id = 0
    // The title (without its parent) of each list on the stack: the next one is titled "<Parent> - <Title>"
    private val baseTitles = ArrayList<CharSequence?>()
    private var isNestedTitles = false
    /**
     * Of the list opened right away, while it's made: the value of the row focused
     */
    private var focusedValue: String? = null

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        presenter = AppDialogPresenter.instance(activity)
        presenter.setView(this)
        manager = AppPreferenceManager(activity)

        // Back closes the top list, its title goes with it
        childFragmentManager.addOnBackStackChangedListener { syncBaseTitles() }
    }

    override fun onPause() {
        super.onPause()
        Log.d(TAG, "onPause")
        // Workaround for dialog that are destroyed with the delay (e.g. transparent dialogs)
        isPaused = true
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume")
        // Workaround for dialog that are destroyed with the delay (e.g. transparent dialogs)
        isPaused = false
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy")
        if (presenter.view === this) {
            presenter.onViewDestroyed()
        }
    }

    override fun onPreferenceStartInitialScreen() {
        // FIX: Can not perform this action after onSaveInstanceState
        // Possible fix: Unable to add window -- token android.os.BinderProxy is not valid; is your activity running?
        if (!Utils.checkActivity(activity)) {
            return
        }

        try {
            // Fix mPresenter in null after init stage.
            // Seems concurrency between dialogs.
            presenter.setView(this)

            presenter.onViewInitialized()
        } catch (e: IllegalStateException) {
            // NOP
        }
    }

    override fun onPreferenceStartFragment(preferenceFragment: PreferenceFragment, preference: Preference): Boolean {
        // Contains only child fragments.
        return false
    }

    override fun onPreferenceStartScreen(preferenceFragment: PreferenceFragment, preferenceScreen: PreferenceScreen): Boolean {
        // Contains only child fragments.
        return false
    }

    private fun buildPreferenceFragment(categories: List<OptionCategory>?, title: CharSequence?): AppPreferenceFragment {
        val fragment = AppPreferenceFragment()
        fragment.setCategories(categories)
        fragment.setTitle(title)
        fragment.enableTransparent(isTransparent)
        fragment.setFocusedItem(presenter.focusedItem)
        builtLists.add(WeakReference(fragment))
        return fragment
    }

    override fun show(
        categories: List<OptionCategory>?,
        title: CharSequence?,
        isExpandable: Boolean,
        isTransparent: Boolean,
        isOverlay: Boolean,
        id: Int
    ) {
        if (!Utils.checkActivity(activity)) {
            return
        }

        val isSingleCategory = isExpandable && categories != null && categories.size == 1
        // Popping the back stack throws once the state is saved (after onPause): then it opens over the lists shown
        val isReplace = !isSingleCategory && !isPaused && presenter.isReplaceEnabled

        if (isReplace) {
            popBackStackAll()
        }

        // Only root fragment could make other fragments in the stack transparent
        val stackIsEmpty = isReplace || childFragmentManager.backStackEntryCount == 0
        this.isTransparent = if (stackIsEmpty) isTransparent else this.isTransparent
        this.isOverlay = isOverlay
        this.id = id

        if (isSingleCategory) {
            val category = categories!![0]
            if (category.options != null) {
                // The row focused, of the list opened right away (e.g. a setting the settings search opens)
                val focused = presenter.focusedItem
                focusedValue = if (focused != null && category.options!!.contains(focused)) focused.toString() else null
                manager.createPreference(category)?.let { showPreference(null, it) }
                focusedValue = null
            }
        } else {
            val fragment = buildPreferenceFragment(categories, createTitle(title))

            if (isReplace) {
                replacePreferenceFragment(fragment)
            } else {
                startPreferenceFragment(fragment)
            }

            baseTitles.add(title)
        }
    }

    /**
     * The first list: "<prefix> - <title>" when the dialog has a prefix (e.g. "Player - Video").
     * The next ones: "<parent> - <title>" when the dialog titles them (e.g. "General - Playback mode").
     */
    private fun createTitle(baseTitle: CharSequence?): CharSequence? {
        if (baseTitle == null) {
            return null
        }

        val parentTitle: CharSequence?

        if (baseTitles.isEmpty()) {
            parentTitle = presenter.titlePrefix
            isNestedTitles = presenter.isNestedTitlesEnabled
        } else {
            parentTitle = if (isNestedTitles) baseTitles[baseTitles.size - 1] else null
        }

        return if (parentTitle != null) String.format("%s - %s", parentTitle, baseTitle) else baseTitle
    }

    /**
     * A list per back stack entry, plus the first one
     */
    private fun syncBaseTitles() {
        val size = childFragmentManager.backStackEntryCount + 1

        while (baseTitles.size > size) {
            baseTitles.removeAt(baseTitles.size - 1)
        }
    }

    override fun onPreferenceDisplayDialog(@NonNull caller: PreferenceFragment, @NonNull pref: Preference): Boolean {
        return showPreference(caller, pref)
    }

    /**
     * Shows the preference's own dialog: the caller is null when opened from the code, as a list opened right away is
     */
    private fun showPreference(@Nullable caller: PreferenceFragment?, @NonNull pref: Preference): Boolean {
        // Fix: IllegalStateException: Activity has been destroyed
        // Possible fix: Unable to add window -- token android.os.BinderProxy is not valid; is your activity running?
        if (!Utils.checkActivity(activity)) {
            return false
        }

        val baseTitle = pref.title

        if (pref is DialogPreference) {
            pref.dialogTitle = createTitle(baseTitle)
        }

        if (pref is ReorderListPreference) {
            val f = ReorderListPreferenceDialogFragment.newInstance(pref.key)
            f.enableTransparent(isTransparent)
            f.setTargetFragment(caller, 0)
            f.setPreference(pref)
            startPreferenceFragment(f)
            baseTitles.add(baseTitle)

            return true
        } else if (pref is StringListPreference) {
            val f = StringListPreferenceDialogFragment.newInstanceStringList(pref.key)
            f.enableTransparent(isTransparent)
            f.setTargetFragment(caller, 0)
            f.setPreference(pref)
            startPreferenceFragment(f)
            baseTitles.add(baseTitle)

            return true
        } else if (pref is ListPreference) {
            val f = RadioListPreferenceDialogFragment.newInstanceSingle(pref.key)
            f.setFocusedValue(focusedValue)
            f.enableTransparent(isTransparent)
            f.setTargetFragment(caller, 0)
            f.setPreference(pref)
            startPreferenceFragment(f)
            baseTitles.add(baseTitle)

            return true
        } else if (pref is ChatPreference) {
            val f = ChatPreferenceDialogFragment.newInstance(pref.chatReceiver, pref.key)
            f.enableTransparent(isTransparent)
            f.setTargetFragment(caller, 0)
            f.setPreference(pref)
            startPreferenceFragment(f)
            baseTitles.add(baseTitle)

            return true
        } else if (pref is CommentsPreference) {
            (activity as MotherActivity).enableThrottleKeyDown(true)
            val f = CommentsPreferenceDialogFragment.newInstance(pref.commentsReceiver, pref.key)
            f.enableTransparent(isTransparent)
            f.setTargetFragment(caller, 0)
            f.setPreference(pref)
            startPreferenceFragment(f)
            baseTitles.add(baseTitle)

            return true
        } else if (pref is MultiSelectListPreference) {
            val f = LeanbackListPreferenceDialogFragment.newInstanceMulti(pref.key)
            f.setFocusedValue(focusedValue)
            f.setTargetFragment(caller, 0)
            f.setPreference(pref)
            startPreferenceFragment(f)
            baseTitles.add(baseTitle)
        } else {
            // Single button item. Imitate click on it (expandable = true).
            pref.onPreferenceClickListener?.onPreferenceClick(pref)

            return false
        }

        // NOTE: Transparent CheckedList should be placed here (just in case you'll need it).

        //return super.onPreferenceDisplayDialog(caller, pref);
        return true
    }

    /**
     * Fix possible state loss!!!
     */
    override fun startPreferenceFragment(@NonNull fragment: Fragment) {
        val transaction = childFragmentManager.beginTransaction()
        val prevFragment = childFragmentManager.findFragmentByTag(PREFERENCE_FRAGMENT_TAG)
        if (prevFragment != null) {
            transaction
                .addToBackStack(null)
                .replace(androidx.leanback.preference.R.id.settings_preference_fragment_container, fragment, PREFERENCE_FRAGMENT_TAG)
        } else {
            transaction
                .add(androidx.leanback.preference.R.id.settings_preference_fragment_container, fragment, PREFERENCE_FRAGMENT_TAG)
        }
        // Fix possible state loss!!!
        transaction.commitAllowingStateLoss()
    }

    /**
     * In place of the list shown: Back doesn't go to it (see AppDialogPresenter#enableReplace)
     */
    private fun replacePreferenceFragment(@NonNull fragment: Fragment) {
        childFragmentManager.beginTransaction()
            .replace(androidx.leanback.preference.R.id.settings_preference_fragment_container, fragment, PREFERENCE_FRAGMENT_TAG)
            // Fix possible state loss!!!
            .commitAllowingStateLoss()
    }

    /**
     * Down to the first list. Before the next one is committed: the transactions run in order.
     * Even with nothing on the back stack yet: a list still being added (e.g. a row opened just before) is popped too.
     */
    private fun popBackStackAll() {
        childFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        baseTitles.clear()
    }

    override fun finish() {
        activity?.finish()
    }

    override fun goBack() {
        if (canGoBack()) {
            childFragmentManager.popBackStack()
        } else {
            finish()
        }
    }

    override fun clearBackstack() {
        // this manager holds entire back stack
        Helpers.setField(this, "mChildFragmentManager", null)
        baseTitles.clear()
    }

    override fun canGoBack(): Boolean {
        return childFragmentManager.backStackEntryCount > 0
    }

    override fun isShown(): Boolean {
        return isVisible && userVisibleHint
    }

    override fun isTransparent(): Boolean {
        return isTransparent
    }

    override fun isOverlay(): Boolean {
        return isOverlay
    }

    override fun isPaused(): Boolean {
        return isPaused
    }

    override fun isPage(): Boolean {
        return false
    }

    override fun getViewId(): Int {
        return id
    }

    /**
     * The items' states changed (see AppDialogPresenter.onSettingsSynced): the preferences of the lists built take them, then a
     * list shown over its preference (a checked or radio list) reads them from it. In place, the focus where it is.
     */
    override fun refreshStates() {
        manager.refreshStates()

        for (i in builtLists.size - 1 downTo 0) {
            val list = builtLists[i].get()

            if (list == null) {
                builtLists.removeAt(i)
            } else {
                list.refreshStates()
            }
        }

        val shown = childFragmentManager.findFragmentByTag(PREFERENCE_FRAGMENT_TAG)

        if (shown is LeanbackListPreferenceDialogFragment) {
            shown.refreshSelections()
        }
    }

    /**
     * The list shown over the preference made of the category (its key, see AppPreferenceManager#initDialogPreference)
     */
    override fun isListShown(category: OptionCategory?): Boolean {
        val shown = childFragmentManager.findFragmentByTag(PREFERENCE_FRAGMENT_TAG)

        if (shown !is LeanbackListPreferenceDialogFragment) {
            return false
        }

        val preference = shown.preference

        return preference != null && Helpers.equals(category.toString(), preference.key)
    }

    fun onFinish() {
        presenter.onFinish()
    }

    class AppPreferenceFragment : LeanbackPreferenceFragment() {
        private var categories: List<OptionCategory>? = null
        private lateinit var extractedContext: Context
        private var manager: AppPreferenceManager? = null
        private var titleText: CharSequence? = null
        private var isTransparent = false
        private var focusedItem: OptionItem? = null

        override fun onCreatePreferences(bundle: Bundle?, s: String?) {
            // Note, place in field with different name to avoid field overlapping
            extractedContext = Helpers.getField(this, "mStyledContext") as Context
            // Note, don't use external manager (probable focus lost and visual bugs)
            manager = AppPreferenceManager(extractedContext)

            initPrefs()

            Log.d(TAG, "onCreatePreferences")
        }

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
            val view = super.onCreateView(inflater, container, savedInstanceState)

            if (isTransparent && view != null) {
                // Enable transparent shadow outline on parent (R.id.settings_preference_fragment_container)
                ViewUtil.enableTransparentDialog(activity, parentFragment?.view)
                // Enable transparency on child fragment itself (isn't attached to parent yet)
                ViewUtil.enableTransparentDialog(activity, view)
            }

            return view
        }

        private fun initPrefs() {
            val screen = preferenceManager.createPreferenceScreen(extractedContext)
            setPreferenceScreen(screen)

            screen.title = titleText

            addPreferences(screen)
        }

        private fun addPreferences(screen: PreferenceScreen) {
            var focused: Preference? = null
            val categories = categories

            if (categories != null) {
                for (category in categories) {
                    val items = category.options
                    if (items != null) {
                        val preference = manager!!.createPreference(category) ?: continue
                        screen.addPreference(preference)

                        val focusedItem = focusedItem
                        if (focused == null && focusedItem != null && items.contains(focusedItem)) {
                            focused = preference
                        }
                    }
                }
            }

            // Selected once the list is there (see AppDialogPresenter#setFocusedItem)
            if (focused != null) {
                scrollToPreference(focused)
            }
        }

        /**
         * See AppDialogFragment#refreshStates
         */
        fun refreshStates() {
            manager?.refreshStates()
        }

        override fun onDisplayPreferenceDialog(preference: Preference) {
            super.onDisplayPreferenceDialog(preference)
        }

        override fun onPreferenceTreeClick(preference: Preference): Boolean {
            return super.onPreferenceTreeClick(preference)
        }

        fun setCategories(categories: List<OptionCategory>?) {
            this.categories = categories
        }

        override fun setTitle(title: CharSequence?) {
            super.setTitle(title)

            titleText = title
        }

        fun enableTransparent(enable: Boolean) {
            isTransparent = enable
        }

        /**
         * The row that has the focus when the list opens, null for the first one
         */
        fun setFocusedItem(item: OptionItem?) {
            focusedItem = item
        }
    }

    private companion object {
        private val TAG = AppDialogFragment::class.java.simpleName
        private const val PREFERENCE_FRAGMENT_TAG = "androidx.leanback.preference.LeanbackSettingsFragment.PREFERENCE_FRAGMENT"
    }
}
