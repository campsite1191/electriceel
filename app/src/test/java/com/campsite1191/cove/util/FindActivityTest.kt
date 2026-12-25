package com.campsite1191.cove.util

import android.app.Activity
import android.content.ContextWrapper
import android.view.ContextThemeWrapper
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Utils#findActivity: the activity of a view's context, also when a theme wraps it, and none for a context without one
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class FindActivityTest {
    private lateinit var activity: Activity

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    }

    @Test
    fun theActivityItself() {
        assertSame(activity, Utils.findActivity(activity))
    }

    /**
     * A themed view's context (e.g. a section's theme overlay)
     */
    @Test
    fun throughAThemeWrapper() {
        assertSame(activity, Utils.findActivity(ContextThemeWrapper(activity, android.R.style.Theme_Black)))
    }

    @Test
    fun throughWrappersOfWrappers() {
        val wrapped = ContextWrapper(ContextThemeWrapper(activity, android.R.style.Theme_Black))

        assertSame(activity, Utils.findActivity(wrapped))
    }

    @Test
    fun noneForTheApplication() {
        assertNull(Utils.findActivity(RuntimeEnvironment.getApplication()))
        assertNull(Utils.findActivity(ContextThemeWrapper(RuntimeEnvironment.getApplication(), android.R.style.Theme_Black)))
    }

    @Test
    fun noneForNull() {
        assertNull(Utils.findActivity(null))
    }
}
