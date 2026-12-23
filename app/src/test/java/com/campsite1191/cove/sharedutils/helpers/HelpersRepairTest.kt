package com.campsite1191.cove.util.helpers

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Behaviour kept by the Kotlin repairs of Helpers, AppInfoHelpers and the JVM-facing signatures
 * they expose (equalsAny vararg, Parser SAM, parse/merge list helpers).
 */
@RunWith(RobolectricTestRunner::class)
class HelpersRepairTest {
    @Test
    fun equalsAnyKeepsTheStringOverload() {
        assertTrue(Helpers.equalsAny("a", "b", "a"))
        assertFalse(Helpers.equalsAny("a", "b", "c"))
        assertTrue(Helpers.equalsAny(null as String?, null))
        assertTrue(Helpers.equalsAny("x", *arrayOf("y", "x")))
    }

    @Test
    fun equalsAnyKeepsTheBoxedIntOverload() {
        val three: Int? = 3
        assertTrue(Helpers.equalsAny(three, *arrayOf<Int?>(1, 3)))
        assertFalse(Helpers.equalsAny(three, *arrayOf<Int?>(1, 2)))
        val nothing: Int? = null
        assertTrue(Helpers.equalsAny(nothing, *arrayOf<Int?>(1, null)))
    }

    @Test
    fun parseStrListSkipsNullsAndKeepsOrder() {
        assertEquals(listOf("1", "2", "3"), Helpers.parseStrList(arrayOf("1%AR%2%AR%3"), 0))
        assertEquals(listOf("a", "b"), Helpers.parseStrList(arrayOf("a%AR%null%AR%b"), 0))
        assertEquals(emptyList<String>(), Helpers.parseStrList(arrayOf("   "), 0))
        assertEquals(emptyList<String>(), Helpers.parseStrList(null, 0))
        assertEquals(emptyList<String>(), Helpers.parseStrList(arrayOf("1"), 1))
    }

    @Test
    fun parseIntListAndParseLongListUseDefaultsForBadItems() {
        assertEquals(listOf(1, -1, 3), Helpers.parseIntList(arrayOf("1%AR%bad%AR%3"), 0))
        assertEquals(
            listOf(1L, -1L, 3L),
            Helpers.parseLongList(arrayOf("1%AR%99999999999999999999%AR%3"), 0)
        )
    }

    @Test
    fun parseListAcceptsJavaSamParser() {
        val upper = Helpers.parseList("|", "a|b") { spec -> spec?.uppercase() }
        assertEquals(listOf("A", "B"), upper)
        assertEquals(emptyList<String>(), Helpers.parseList<String>("|", "a|b") { null })
    }

    @Test
    fun mergeListKeepsTheDelimiterAndEmptyRepresentation() {
        assertEquals("a%AR%b%AR%c", Helpers.mergeList(listOf("a", "b", "c")))
        assertEquals("a|b", Helpers.mergeList("|", listOf("a", "b")))
        assertEquals(" ", Helpers.mergeList(emptyList<String>()))
    }

    @Test
    fun isUserAppRejectsNullApplicationInfo() {
        assertFalse(Helpers.isUserApp(null))

        val missingInfo = PackageInfo()
        missingInfo.applicationInfo = null
        assertFalse(Helpers.isUserApp(missingInfo))

        val userApp = PackageInfo()
        val userAppInfo = ApplicationInfo()
        userApp.applicationInfo = userAppInfo
        userAppInfo.flags = 0
        assertTrue(Helpers.isUserApp(userApp))

        userAppInfo.flags = ApplicationInfo.FLAG_SYSTEM
        assertFalse(Helpers.isUserApp(userApp))

        userAppInfo.flags = ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        assertFalse(Helpers.isUserApp(userApp))
    }

    @Test
    fun isCallableReturnsFalseForAnUnresolvableIntent() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(Helpers.isCallable(context, Intent("com.campsite1191.cove.util.ACTION_DOES_NOT_EXIST")))
    }

    @Test
    fun appInfoHelpersHandleMissingComponents() {
        val context = RuntimeEnvironment.getApplication()

        assertNull(AppInfoHelpers.getActivityLabel(context, null as String?))
        assertEquals("No Label", AppInfoHelpers.getActivityLabel(context, "com.example.MissingActivity"))
        assertNull(AppInfoHelpers.getActivityInfo(context, ComponentName(context, "com.example.MissingActivity")))
        assertEquals(
            context.applicationInfo.loadLabel(context.packageManager).toString(),
            AppInfoHelpers.getAppLabel(context)
        )
    }
}
