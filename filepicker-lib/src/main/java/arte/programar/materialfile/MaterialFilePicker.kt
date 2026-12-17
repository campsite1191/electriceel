package arte.programar.materialfile

import android.app.Activity
import android.app.Fragment
import android.content.Intent
import java.io.File
import java.util.ArrayList
import java.util.regex.Pattern
import arte.programar.materialfile.filter.CompositeFilter
import arte.programar.materialfile.filter.FileFilter
import arte.programar.materialfile.filter.HiddenFilter
import arte.programar.materialfile.filter.PatternFilter
import arte.programar.materialfile.ui.FilePickerActivity

open class MaterialFilePicker {
    private var mActivity: Activity? = null

    private var mFragment: Fragment? = null
    private var mSupportFragment: androidx.fragment.app.Fragment? = null

    private var mFilePickerClass: Class<out FilePickerActivity> = FilePickerActivity::class.java

    private var mFileFilter: Pattern? = null
    private var mDirectoriesFilter: Boolean = false
    private var mRootPath: String? = null
    private var mCurrentPath: String? = null
    private var mShowHidden: Boolean = false
    private var mCloseable: Boolean = true
    private var mTitle: CharSequence? = null

    /**
     * Specifies activity, which will be used to
     * start file picker
     */
    fun withActivity(activity: Activity): MaterialFilePicker = apply {
        if (mSupportFragment != null || mFragment != null) {
            throw RuntimeException("You must pass either Activity, Fragment or SupportFragment")
        }

        mActivity = activity
    }

    /**
     * Specifies fragment, which will be used to
     * start file picker
     */
    fun withFragment(fragment: Fragment): MaterialFilePicker = apply {
        if (mSupportFragment != null || mActivity != null) {
            throw RuntimeException("You must pass either Activity, Fragment or SupportFragment")
        }

        mFragment = fragment
    }

    /**
     * Specifies support fragment which will be used to
     * start file picker
     */
    fun withSupportFragment(fragment: androidx.fragment.app.Fragment): MaterialFilePicker = apply {
        if (mActivity != null || mFragment != null) {
            throw RuntimeException("You must pass either Activity, Fragment or SupportFragment")
        }

        mSupportFragment = fragment
    }

    /**
     * Hides files that matched by specified regular expression.
     * Use [withFilterDirectories] method
     * to enable directories filtering
     */
    fun withFilter(pattern: Pattern?): MaterialFilePicker = apply {
        mFileFilter = pattern
    }

    /**
     * If directoriesFilter is true directories will also be affected by filter,
     * the default value of directories filter is false
     *
     * @see withFilter
     */
    fun withFilterDirectories(directoriesFilter: Boolean): MaterialFilePicker = apply {
        mDirectoriesFilter = directoriesFilter
    }

    /**
     * Specifies root directory for picker,
     * user can't go upper that specified path
     */
    fun withRootPath(rootPath: String?): MaterialFilePicker = apply {
        mRootPath = rootPath
    }

    /**
     * Specifies start directory for picker,
     * which will be shown to user at the beginning
     */
    fun withPath(path: String?): MaterialFilePicker = apply {
        mCurrentPath = path
    }

    /**
     * Show or hide hidden files in picker
     */
    fun withHiddenFiles(show: Boolean): MaterialFilePicker = apply {
        mShowHidden = show
    }

    /**
     * Show or hide close menu in picker
     */
    fun withCloseMenu(closeable: Boolean): MaterialFilePicker = apply {
        mCloseable = closeable
    }

    /**
     * Set title of picker
     */
    fun withTitle(title: CharSequence?): MaterialFilePicker = apply {
        mTitle = title
    }

    fun withCustomActivity(customActivityClass: Class<out FilePickerActivity>): MaterialFilePicker = apply {
        mFilePickerClass = customActivityClass
    }

    /**
     * Open Material File Picker activity.
     * You should set Activity or Fragment before calling this method
     *
     * @see withActivity
     * @see withFragment
     * @see withSupportFragment
     */
    fun start(requestCode: Int) {
        val intent = getIntent()
        getActivity()?.startActivityForResult(intent, requestCode)
    }

    // Public because of https://github.com/nbsp-team/MaterialFilePicker/issues/113
    fun getIntent(): Intent {
        val filter = getFilter()

        val activity = getActivity()
            ?: throw IllegalStateException("Activity is not available")
        val intent = Intent(activity, mFilePickerClass)
        intent.putExtra(FilePickerActivity.ARG_FILTER, filter)
        intent.putExtra(FilePickerActivity.ARG_CLOSEABLE, mCloseable)

        val rootPath = mRootPath
        if (rootPath != null) {
            intent.putExtra(FilePickerActivity.ARG_START_FILE, File(rootPath))
        }

        val currentPath = mCurrentPath
        if (currentPath != null) {
            intent.putExtra(FilePickerActivity.ARG_CURRENT_FILE, File(currentPath))
        }

        val title = mTitle
        if (title != null) {
            intent.putExtra(FilePickerActivity.ARG_TITLE, title)
        }

        return intent
    }

    private fun getActivity(): Activity? {
        if (mActivity == null && mFragment == null && mSupportFragment == null) {
            throw RuntimeException(
                "You must pass Activity/Fragment by calling " +
                    "withActivity/withFragment/withSupportFragment and " +
                    "withActivityResultApi method"
            )
        }

        if (mActivity != null) {
            return mActivity
        }
        if (mFragment != null) {
            return mFragment?.activity
        }
        return mSupportFragment?.activity
    }

    private fun getFilter(): CompositeFilter {
        val filters = ArrayList<FileFilter>()

        if (!mShowHidden) {
            filters.add(HiddenFilter())
        }

        mFileFilter?.let {
            filters.add(PatternFilter(it, mDirectoriesFilter))
        }

        return CompositeFilter(filters)
    }
}
