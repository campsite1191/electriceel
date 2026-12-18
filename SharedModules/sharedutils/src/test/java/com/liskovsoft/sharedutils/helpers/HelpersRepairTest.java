package com.liskovsoft.sharedutils.helpers;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Behaviour kept by the Kotlin repairs of Helpers, AppInfoHelpers and the JVM-facing signatures
 * they expose (equalsAny vararg, Parser SAM, parse/merge list helpers).
 */
@RunWith(RobolectricTestRunner.class)
public class HelpersRepairTest {
    @Test
    public void equalsAnyKeepsTheStringOverload() {
        assertTrue(Helpers.equalsAny("a", "b", "a"));
        assertFalse(Helpers.equalsAny("a", "b", "c"));
        assertTrue(Helpers.equalsAny((String) null, (String) null));
        assertTrue(Helpers.equalsAny("x", new String[]{"y", "x"}));
    }

    @Test
    public void equalsAnyKeepsTheBoxedIntOverload() {
        assertTrue(Helpers.equalsAny((Integer) 3, new Integer[]{1, 3}));
        assertFalse(Helpers.equalsAny((Integer) 3, new Integer[]{1, 2}));
        assertTrue(Helpers.equalsAny((Integer) null, new Integer[]{1, null}));
    }

    @Test
    public void parseStrListSkipsNullsAndKeepsOrder() {
        assertEquals(Arrays.asList("1", "2", "3"), Helpers.parseStrList(new String[]{"1%AR%2%AR%3"}, 0));
        assertEquals(Arrays.asList("a", "b"), Helpers.parseStrList(new String[]{"a%AR%null%AR%b"}, 0));
        assertEquals(Collections.emptyList(), Helpers.parseStrList(new String[]{"   "}, 0));
        assertEquals(Collections.emptyList(), Helpers.parseStrList(null, 0));
        assertEquals(Collections.emptyList(), Helpers.parseStrList(new String[]{"1"}, 1));
    }

    @Test
    public void parseIntListAndParseLongListUseDefaultsForBadItems() {
        assertEquals(Arrays.asList(1, -1, 3), Helpers.parseIntList(new String[]{"1%AR%bad%AR%3"}, 0));
        assertEquals(Arrays.asList(1L, -1L, 3L),
                Helpers.parseLongList(new String[]{"1%AR%99999999999999999999%AR%3"}, 0));
    }

    @Test
    public void parseListAcceptsJavaSamParser() {
        List<String> upper = Helpers.parseList("|", "a|b", spec -> spec == null ? null : spec.toUpperCase());
        assertEquals(Arrays.asList("A", "B"), upper);
        assertEquals(Collections.emptyList(), Helpers.<String>parseList("|", "a|b", spec -> null));
    }

    @Test
    public void mergeListKeepsTheDelimiterAndEmptyRepresentation() {
        assertEquals("a%AR%b%AR%c", Helpers.mergeList(Arrays.asList("a", "b", "c")));
        assertEquals("a|b", Helpers.mergeList("|", Arrays.asList("a", "b")));
        assertEquals(" ", Helpers.mergeList(Collections.<String>emptyList()));
    }

    @Test
    public void isUserAppRejectsNullApplicationInfo() {
        assertFalse(Helpers.isUserApp(null));

        PackageInfo missingInfo = new PackageInfo();
        missingInfo.applicationInfo = null;
        assertFalse(Helpers.isUserApp(missingInfo));

        PackageInfo userApp = new PackageInfo();
        userApp.applicationInfo = new ApplicationInfo();
        userApp.applicationInfo.flags = 0;
        assertTrue(Helpers.isUserApp(userApp));

        userApp.applicationInfo.flags = ApplicationInfo.FLAG_SYSTEM;
        assertFalse(Helpers.isUserApp(userApp));

        userApp.applicationInfo.flags = ApplicationInfo.FLAG_UPDATED_SYSTEM_APP;
        assertFalse(Helpers.isUserApp(userApp));
    }

    @Test
    public void isCallableReturnsFalseForAnUnresolvableIntent() {
        Context context = RuntimeEnvironment.getApplication();
        assertFalse(Helpers.isCallable(context, new Intent("com.liskovsoft.sharedutils.ACTION_DOES_NOT_EXIST")));
    }

    @Test
    public void appInfoHelpersHandleMissingComponents() {
        Context context = RuntimeEnvironment.getApplication();

        assertNull(AppInfoHelpers.getActivityLabel(context, (String) null));
        assertEquals("No Label", AppInfoHelpers.getActivityLabel(context, "com.example.MissingActivity"));
        assertNull(AppInfoHelpers.getActivityInfo(context, new ComponentName(context, "com.example.MissingActivity")));
        assertEquals(context.getApplicationInfo().loadLabel(context.getPackageManager()).toString(),
                AppInfoHelpers.getAppLabel(context));
    }
}
