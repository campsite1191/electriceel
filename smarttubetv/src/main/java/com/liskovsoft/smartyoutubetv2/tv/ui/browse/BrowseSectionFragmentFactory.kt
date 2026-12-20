package com.liskovsoft.smartyoutubetv2.tv.ui.browse

import android.util.Log
import androidx.fragment.app.Fragment
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.Row
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.dialog.ErrorDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.Section
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.VideoSection
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings.SettingsGridFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.MultiVideoGridFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.ShortsGridFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.VideoGridFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.VideoRowsFragment

class BrowseSectionFragmentFactory(
    private val sectionSelectedListener: OnSectionSelectedListener?
) : BrowseSupportFragment.FragmentFactory<Fragment>() {
    companion object {
        private val TAG = BrowseSectionFragmentFactory::class.java.simpleName
    }

    private var currentFragment: Fragment? = null
    private var fragmentType = BrowseSection.TYPE_GRID
    private var selectedItemIndex = -1
    private var selectedItem: Video? = null
    private var onSectionSelected: Runnable? = null

    fun interface OnSectionSelectedListener {
        fun onSectionSelected(row: Row)
    }

    constructor() : this(null)

    /**
     * Called each time when header is changed.<br></br>
     * So, no need to clear state.
     */
    override fun createFragment(rowObj: Any): Fragment {
        Log.d(TAG, "Creating PageRow fragment")

        val row = rowObj as Row

        val header = row.getHeaderItem()

        if (header is SectionHeaderItem) {
            fragmentType = header.getType()
        }

        val fragment: Fragment? = when (fragmentType) {
            BrowseSection.TYPE_ROW -> VideoRowsFragment()
            BrowseSection.TYPE_GRID -> {
                val gridFragment = VideoGridFragment()
                if (header is SectionHeaderItem) {
                    gridFragment.setMessage(header.getSection().getMessage())
                }
                gridFragment
            }
            BrowseSection.TYPE_SHORTS_GRID -> ShortsGridFragment()
            BrowseSection.TYPE_SETTINGS_GRID -> SettingsGridFragment()
            BrowseSection.TYPE_MULTI_GRID -> MultiVideoGridFragment()
            BrowseSection.TYPE_ERROR -> ErrorDialogFragment((header as SectionHeaderItem).getSection().getData() as ErrorFragmentData)
            else -> null
        }

        if (fragment != null) {
            currentFragment = fragment

            runListeners(row)

            setCurrentFragmentItemIndex(selectedItemIndex)
            selectCurrentFragmentItem(selectedItem)

            return fragment
        }

        throw IllegalArgumentException(String.format("Invalid row %s", rowObj))
    }

    fun updateCurrentFragment(group: SettingsGroup?) {
        if (group == null) {
            return
        }

        val currentFragment = currentFragment
        if (currentFragment == null) {
            Log.e(TAG, "Page row fragment not initialized for group: " + group.getTitle())
            return
        }

        if (currentFragment is SettingsSection) {
            (currentFragment as SettingsSection).update(group)
        } else {
            Log.e(TAG, "updateFragment: Page group fragment has incompatible type: " + currentFragment.javaClass.simpleName)
        }
    }

    fun updateCurrentFragment(group: VideoGroup?) {
        if (group == null) {
            return
        }

        val currentFragment = currentFragment
        if (currentFragment == null) {
            Log.e(TAG, "Page row fragment not initialized for group: " + group.getTitle())
            return
        }

        updateVideoFragment(currentFragment, group)
    }

    fun clearCurrentFragment() {
        val currentFragment = currentFragment
        if (currentFragment != null) {
            clearFragment(currentFragment)
        }
    }

    fun isEmpty(): Boolean {
        val currentFragment = currentFragment
        if (currentFragment is Section) {
            return currentFragment.isEmpty()
        }

        return false
    }

    fun getCurrentFragment(): Fragment? {
        return currentFragment
    }

    fun cleanup() {
        Utils.removeCallbacks(onSectionSelected)
        currentFragment = null
        onSectionSelected = null
    }

    fun getCurrentFragmentItemIndex(): Int {
        val currentFragment = currentFragment
        if (currentFragment is VideoSection) {
            return currentFragment.getPosition()
        }

        return -1
    }

    fun setCurrentFragmentItemIndex(index: Int) {
        if (index < 0) {
            return
        }

        selectedItemIndex = index
        selectedItem = null

        val currentFragment = currentFragment
        if (currentFragment is VideoSection) {
            currentFragment.setPosition(index)
            selectedItemIndex = -1
        }
    }

    fun selectCurrentFragmentItem(item: Video?) {
        if (item == null) {
            return
        }

        selectedItem = item
        selectedItemIndex = -1

        val currentFragment = currentFragment
        if (currentFragment is VideoSection) {
            currentFragment.selectItem(item)
            selectedItem = null
        }
    }

    private fun updateVideoFragment(fragment: Fragment, group: VideoGroup) {
        if (fragment is VideoSection) {
            fragment.update(group)
        } else {
            Log.e(TAG, "updateFragment: Page group fragment has incompatible type: " + fragment.javaClass.simpleName)
        }
    }

    private fun clearFragment(fragment: Fragment) {
        if (fragment is Section) {
            fragment.clear()
        } else {
            Log.e(TAG, "clearFragment: Page group fragment has incompatible type: " + fragment.javaClass.simpleName)
        }
    }

    private fun runListeners(row: Row) {
        Utils.removeCallbacks(onSectionSelected)

        // give a chance to clear pending updates
        onSectionSelected = Runnable {
            sectionSelectedListener?.onSectionSelected(row)
        }

        // Wait till the main fragment changed
        Utils.postDelayed(onSectionSelected, 100L)
    }
}
