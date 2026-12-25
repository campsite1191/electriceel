package com.campsite1191.cove.ui.dialogs

import android.annotation.SuppressLint
import android.app.Fragment
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.preference.PreferenceFragment
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerViewAccessibilityDelegate
import com.campsite1191.cove.R

/**
 * A list of a dialog panel: the title on top and the preference rows in a plain RecyclerView below. Replaces the
 * Leanback preference fragment.
 */
@Suppress("DEPRECATION")
abstract class DialogPanelPreferenceFragment : PreferenceFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = inflater.inflate(R.layout.dialog_panel_preference, container, false)
        val mainFrame = root.findViewById<ViewGroup>(R.id.main_frame)
        val content = super.onCreateView(inflater, mainFrame, savedInstanceState)

        if (content != null) {
            mainFrame.addView(content)
        }

        return root
    }

    override fun onCreateRecyclerView(
        inflater: LayoutInflater,
        parent: ViewGroup,
        savedInstanceState: Bundle?
    ): RecyclerView {
        val list = inflater.inflate(R.layout.dialog_panel_preference_list, parent, false) as RecyclerView

        list.layoutManager = onCreateLayoutManager()
        list.setAccessibilityDelegateCompat(RecyclerViewAccessibilityDelegate(list))

        return list
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        updateTitle(preferenceScreen?.title)
    }

    open fun updateTitle(title: CharSequence?) {
        view?.findViewById<TextView>(R.id.decor_title)?.text = title
    }

    // PreferenceFragment's callbacks (row clicks, its own dialogs) live on the host dialog fragment
    @SuppressLint("RestrictedApi")
    override fun getCallbackFragment(): Fragment? = parentFragment
}
