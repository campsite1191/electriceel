package arte.programar.materialfile.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.text.TextUtils
import android.view.Menu
import android.view.MenuItem
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import java.io.File
import java.io.Serializable
import java.lang.reflect.Field
import java.util.ArrayList
import java.util.Collections
import java.util.regex.Pattern
import arte.programar.materialfile.R
import arte.programar.materialfile.filter.FileFilter
import arte.programar.materialfile.filter.PatternFilter
import arte.programar.materialfile.utils.FileUtils

open class FilePickerActivity : AppCompatActivity(), DirectoryFragment.FileClickListener {

    private lateinit var mToolbar: Toolbar

    private var mStart: File? = null
    private var mCurrent: File? = null

    private var mTitle: CharSequence? = null

    private var mCloseable: Boolean = true

    private var mFilter: FileFilter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_file_picker)

        if (mStart == null) {
            mStart = FileUtils.getFile(applicationContext, "")
            mCurrent = mStart
        }

        initArguments(savedInstanceState)
        initViews()
        initToolbar()

        if (savedInstanceState == null) {
            initBackStackState()
        }
    }

    private fun initArguments(savedInstanceState: Bundle?) {
        if (intent.hasExtra(ARG_FILTER)) {
            val filter: Serializable? = intent.getSerializableExtra(ARG_FILTER)

            if (filter is Pattern) {
                mFilter = PatternFilter(filter, false)
            } else {
                mFilter = filter as? FileFilter
            }
        }

        if (savedInstanceState != null) {
            mStart = savedInstanceState.getSerializable(STATE_START_FILE) as? File
            mCurrent = savedInstanceState.getSerializable(STATE_CURRENT_FILE) as? File
            updateTitle()
        } else {
            if (intent.hasExtra(ARG_START_FILE)) {
                mStart = intent.getSerializableExtra(ARG_START_FILE) as? File
                mCurrent = mStart
            }

            if (intent.hasExtra(ARG_CURRENT_FILE)) {
                val currentFile = intent.getSerializableExtra(ARG_CURRENT_FILE) as? File
                val start = mStart
                if (currentFile != null && start != null && FileUtils.isParent(currentFile, start)) {
                    mCurrent = currentFile
                }
            }
        }

        if (intent.hasExtra(ARG_TITLE)) {
            mTitle = intent.getCharSequenceExtra(ARG_TITLE)
        }

        if (intent.hasExtra(ARG_CLOSEABLE)) {
            mCloseable = intent.getBooleanExtra(ARG_CLOSEABLE, true)
        }
    }

    private fun initToolbar() {
        setSupportActionBar(mToolbar)

        // Truncate start of path
        try {
            val f: Field = if (TextUtils.isEmpty(mTitle)) {
                mToolbar.javaClass.getDeclaredField("mTitleTextView")
            } else {
                mToolbar.javaClass.getDeclaredField("mSubtitleTextView")
            }

            f.isAccessible = true
            val textView = f.get(mToolbar) as TextView
            textView.ellipsize = TextUtils.TruncateAt.START
        } catch (ignored: Exception) {
        }

        if (!TextUtils.isEmpty(mTitle)) {
            setTitle(mTitle)
        }
        updateTitle()
    }

    private fun initViews() {
        mToolbar = findViewById(R.id.toolbar)
    }

    private fun initBackStackState() {
        val path = ArrayList<File>()

        var current = mCurrent

        while (current != null) {
            path.add(current)

            if (current == mStart) {
                break
            }

            current = FileUtils.getParentOrNull(current)
        }

        Collections.reverse(path)

        for (file in path) {
            addFragmentToBackStack(file)
        }
    }

    private fun updateTitle() {
        val actionBar = supportActionBar ?: return
        val current = mCurrent ?: return

        //final String titlePath = mCurrent.getAbsolutePath();
        // Show only path name
        val titlePath = current.name

        actionBar.setDisplayHomeAsUpEnabled(current.path != mStart?.path)

        if (TextUtils.isEmpty(mTitle)) {
            actionBar.title = titlePath
        } else {
            actionBar.subtitle = titlePath
        }
    }

    private fun addFragmentToBackStack(file: File) {
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.container, DirectoryFragment.getInstance(file, mFilter))
            .addToBackStack(null)
            .commit()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        // MOD: dialog onStop fix
        //getMenuInflater().inflate(R.menu.menu, menu);
        //menu.findItem(R.id.action_close).setVisible(mCloseable);
        return true
    }

    override fun onOptionsItemSelected(menuItem: MenuItem): Boolean {
        // MOD: dialog onStop fix
        //if (menuItem.getItemId() == android.R.id.home) {
        //    onBackPressed();
        //} else if (menuItem.getItemId() == R.id.action_close) {
        //    finish();
        //}
        return super.onOptionsItemSelected(menuItem)
    }

    override fun onBackPressed() {
        if (supportFragmentManager.backStackEntryCount > 1) {
            supportFragmentManager.popBackStack()
            mCurrent = mCurrent?.let { FileUtils.getParentOrNull(it) }
            updateTitle()
        } else {
            setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(STATE_CURRENT_FILE, mCurrent)
        outState.putSerializable(STATE_START_FILE, mStart)
    }

    override fun onFileClicked(clickedFile: File) {
        Handler().postDelayed({ handleFileClicked(clickedFile) }, HANDLE_CLICK_DELAY)
    }

    private fun handleFileClicked(clickedFile: File) {
        if (isFinishing) {
            return
        }

        if (clickedFile.isDirectory) {
            var current = clickedFile
            // If the user wanna go to the emulated directory, he will be taken to the
            // corresponding user emulated folder.
            if (current.absolutePath == "/storage/emulated") {
                current = Environment.getExternalStorageDirectory()
            }
            mCurrent = current
            addFragmentToBackStack(current)
            updateTitle()
        } else {
            setResultAndFinish(clickedFile)
        }
    }

    private fun setResultAndFinish(file: File) {
        val data = Intent()

        data.putExtra(RESULT_FILE_PATH, file.path)
        setResult(Activity.RESULT_OK, data)

        finish()
    }

    companion object {
        const val ARG_START_FILE = "arg_start_path"
        const val ARG_CURRENT_FILE = "arg_current_path"

        const val ARG_FILTER = "arg_filter"
        const val ARG_CLOSEABLE = "arg_closeable"
        const val ARG_TITLE = "arg_title"

        const val STATE_START_FILE = "state_start_path"
        const val RESULT_FILE_PATH = "result_file_path"
        private const val STATE_CURRENT_FILE = "state_current_path"
        private const val HANDLE_CLICK_DELAY = 150L
    }
}
