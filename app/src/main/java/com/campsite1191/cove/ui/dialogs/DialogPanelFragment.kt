package com.campsite1191.cove.ui.dialogs

import android.app.Fragment
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.preference.Preference
import androidx.preference.PreferenceFragment
import androidx.preference.PreferenceScreen
import com.campsite1191.cove.R

/**
 * Host of the dialog panel: the container on the end side of the screen and its stack of preference fragments, Back
 * closing the top list first. Replaces the Leanback settings fragment.
 */
@Suppress("DEPRECATION")
abstract class DialogPanelFragment :
    Fragment(),
    PreferenceFragment.OnPreferenceStartFragmentCallback,
    PreferenceFragment.OnPreferenceStartScreenCallback,
    PreferenceFragment.OnPreferenceDisplayDialogCallback {
    private val backKeyListener = View.OnKeyListener { _, keyCode, _ ->
        if (keyCode == KeyEvent.KEYCODE_BACK) childFragmentManager.popBackStackImmediate() else false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.dialog_panel, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (savedInstanceState == null) {
            onPreferenceStartInitialScreen()
        }
    }

    override fun onResume() {
        super.onResume()
        (view as? DialogPanelRootView)?.onBackKeyListener = backKeyListener
    }

    override fun onPause() {
        super.onPause()
        (view as? DialogPanelRootView)?.onBackKeyListener = null
    }

    abstract fun onPreferenceStartInitialScreen()

    open fun startPreferenceFragment(fragment: Fragment) {
        val transaction = childFragmentManager.beginTransaction()

        if (childFragmentManager.findFragmentByTag(PREFERENCE_FRAGMENT_TAG) != null) {
            transaction
                .addToBackStack(null)
                .replace(R.id.dialog_panel_fragment_container, fragment, PREFERENCE_FRAGMENT_TAG)
        } else {
            transaction.add(R.id.dialog_panel_fragment_container, fragment, PREFERENCE_FRAGMENT_TAG)
        }

        transaction.commit()
    }

    override fun onPreferenceStartFragment(preferenceFragment: PreferenceFragment, preference: Preference): Boolean = false

    override fun onPreferenceStartScreen(preferenceFragment: PreferenceFragment, preferenceScreen: PreferenceScreen): Boolean = false

    override fun onPreferenceDisplayDialog(caller: PreferenceFragment, pref: Preference): Boolean = false

    companion object {
        const val PREFERENCE_FRAGMENT_TAG = "dialog_panel_preference_fragment"
    }
}
