package com.liskovsoft.smartyoutubetv2.tv.ui.browse.dialog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.app.BrowseSupportFragment.MainFragmentAdapter
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.CategoryEmptyError
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.SignInError
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.UpdateFoundData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UpdateChangelog
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.fragments.ErrorSupportFragment

class ErrorDialogFragment(private val dialogData: ErrorFragmentData?) : ErrorSupportFragment(),
    BrowseSupportFragment.MainFragmentAdapterProvider {
    private companion object {
        private const val NORMAL_MAX_LINES = 7 // Override style value 'lb_error_message_max_lines'
        private const val EXPANDED_MAX_LINES = 15
    }

    private val mainFragmentAdapter: MainFragmentAdapter<Fragment> =
        object : MainFragmentAdapter<Fragment>(this) {
            override fun setEntranceTransitionState(state: Boolean) {
                //setEntranceTransitionState(state);
            }
        }

    constructor() : this(null) // "could not find Fragment constructor" fix

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        if (dialogData is UpdateFoundData) {
            // Install update at the top, the changelog under it, left-justified and scrolled (see UpdateChangelog)
            return inflater.inflate(R.layout.fragment_update_found, container, false)
        }

        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val data = dialogData
        if (data is UpdateFoundData) {
            setUpdateContent(view, data)
        }
    }

    override fun onStart() {
        super.onStart()

        setDialogContent()
    }

    private fun setUpdateContent(view: View, data: UpdateFoundData) {
        val button = view.findViewById<Button>(R.id.update_found_install)
        val title = view.findViewById<TextView>(R.id.update_found_title)
        val changes = view.findViewById<TextView>(R.id.update_found_changes)
        val scroll = view.findViewById<ScrollView>(R.id.update_found_scroll)

        button.setText(data.getActionText())
        button.setOnClickListener { data.onAction() }
        title.setText(data.getTitle())
        UpdateChangelog.setChanges(changes, data.getChangesByVersion())
        UpdateChangelog.setupScroll(scroll, button)
    }

    private fun setDialogContent() {
        val data = dialogData
        // The update's page is filled with its view (see setUpdateContent)
        if (data == null || data is UpdateFoundData || getActivity() == null) {
            return
        }

        if (data is CategoryEmptyError || data is SignInError) {
            setImageDrawable(ContextCompat.getDrawable(getActivity()!!, androidx.leanback.R.drawable.lb_ic_sad_cloud))
        }

        setMessage(data.getMessage())

        val textView = Helpers.getField(this, "mTextView") as TextView?
        val imageView = Helpers.getField(this, "mImageView") as ImageView?
        if (textView != null && imageView != null) {
            textView.setMaxLines(if (imageView.getVisibility() == View.GONE) EXPANDED_MAX_LINES else NORMAL_MAX_LINES)
        }

        if (data.getActionText() != null) {
            setButtonText(data.getActionText())
            setButtonClickListener { data.onAction() }
        } else {
            val button = Helpers.getField(this, "mButton") as Button?

            if (button != null) {
                button.setVisibility(View.GONE)
            }
        }
    }

    override fun getMainFragmentAdapter(): MainFragmentAdapter<Fragment> {
        return mainFragmentAdapter
    }
}
