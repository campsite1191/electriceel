package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A fetch with no translation languages kept waits for this run's check of them a second at most: they're only for the subtitle menu,
 * and the check goes on for the next video. EV8S1ENN zqT0j13dZx4 waited 4.3 s for it with subtitles off (see
 * VideoInfoService#applyFixesIfNeeded).
 */
@RunWith(RobolectricTestRunner::class)
class TranslationLanguagesWaitTest {
    @Test
    fun theFetchWaitsASecondAtMost() {
        assertEquals(1_000L, getStaticLong("TRANSLATION_LANGUAGES_WAIT_MS"))
    }

    /**
     * Never run, the check can't end: told as not waited for to its end once the bound is past (1 ms here), not waited for till it ends
     */
    @Test
    fun aCheckStillGoingIsntWaitedForPastTheBound() {
        val check = FutureTask<Void>(Callable { null })

        assertFalse(awaitCheck(check, 1L))
        assertFalse(check.isDone)
    }

    @Test
    fun anEndedCheckOrNoneIsWaitedFor() {
        val check = FutureTask<Void>(Callable { null })
        check.run()

        assertTrue(awaitCheck(check, 1L))
        assertTrue(awaitCheck(null, 1L))
    }

    private fun awaitCheck(check: FutureTask<Void>?, timeoutMs: Long): Boolean {
        val companionField = VideoInfoService::class.java.getDeclaredField("Companion")
        companionField.isAccessible = true
        val companion = companionField.get(null)
        val method = companion.javaClass.getDeclaredMethod("awaitCheck", FutureTask::class.java, Long::class.javaPrimitiveType)
        method.isAccessible = true

        return method.invoke(companion, check, timeoutMs) as Boolean
    }

    private fun getStaticLong(name: String): Long {
        val field = VideoInfoService::class.java.getDeclaredField(name)
        field.isAccessible = true

        return field.getLong(null)
    }
}
