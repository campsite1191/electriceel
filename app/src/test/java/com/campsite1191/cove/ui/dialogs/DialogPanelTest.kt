package com.campsite1191.cove.ui.dialogs

import android.app.Activity
import android.os.Bundle
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.preference.SwitchPreference
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.main.MainApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = MainApplication::class, qualifiers = "w960dp-h540dp-mdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
class DialogPanelTest {
    class PanelPreferenceFragment : DialogPanelPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            val context = preferenceManager.context
            val screen = preferenceManager.createPreferenceScreen(context)
            screen.title = "Player"
            val pref = SwitchPreference(context).apply {
                title = "Autoplay"
                summary = "Starts the next video"
                isPersistent = false
            }
            screen.addPreference(pref)
            setPreferenceScreen(screen)
        }
    }

    class PanelFragment : DialogPanelFragment() {
        override fun onPreferenceStartInitialScreen() {
            startPreferenceFragment(PanelPreferenceFragment())
        }
    }

    @Test
    fun preferencePanel_showsTheTitleAndRowsOfThePreferences() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern_Preferences)
        val container = FrameLayout(activity).apply { id = R.id.browse_container }
        activity.setContentView(container)
        val panel = PanelFragment()
        activity.fragmentManager.beginTransaction().add(R.id.browse_container, panel).commitNow()
        shadowOf(Looper.getMainLooper()).idle()

        val preferenceFragment = panel.childFragmentManager.findFragmentByTag(DialogPanelFragment.PREFERENCE_FRAGMENT_TAG) as? DialogPanelPreferenceFragment
        assertNotNull(preferenceFragment)
        val root = preferenceFragment!!.view!!
        root.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1920, 1080)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals("Player", root.findViewById<TextView>(R.id.decor_title).text.toString())
        val list = root.findViewById<RecyclerView>(android.R.id.list)
        assertNotNull(list)
        assertEquals(1, list.adapter?.itemCount)
        val row = list.findViewHolderForAdapterPosition(0)?.itemView
        assertNotNull(row)
        assertEquals("Autoplay", row!!.findViewById<TextView>(android.R.id.title).text.toString())
        assertEquals("Starts the next video", row.findViewById<TextView>(android.R.id.summary).text.toString())
    }

    @Test
    fun backKey_closesTheTopListBeforeTheDialog() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern_Preferences)
        val container = FrameLayout(activity).apply { id = R.id.browse_container }
        activity.setContentView(container)
        val panel = PanelFragment()
        activity.fragmentManager.beginTransaction().add(R.id.browse_container, panel).commitNow()
        shadowOf(Looper.getMainLooper()).idle()

        panel.startPreferenceFragment(PanelPreferenceFragment())
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, panel.childFragmentManager.backStackEntryCount)

        val panelView = panel.view!!
        panelView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, panel.childFragmentManager.backStackEntryCount)
    }
}
