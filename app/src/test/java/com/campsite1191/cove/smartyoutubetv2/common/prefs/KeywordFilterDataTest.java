package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.KeywordFilterDataEntryPoint;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.util.prefs.GlobalPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class KeywordFilterDataTest {
    private static final String DATA_KEY = "keyword_filter_data";

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication());
        getPrefs().onAccountChanged(null); // the anonymous account
        clearSaved();
    }

    @After
    public void tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null);
        getPrefs().onAccountChanged(null);
        clearSaved();
    }

    @Test
    public void emptyByDefault() {
        KeywordFilterData data = getData();

        assertTrue(data.isEmpty());
        assertFalse(data.isHidden("Anything at all"));
    }

    @Test
    public void keywordsAreSorted() {
        KeywordFilterData data = getData();

        data.addKeyword("unboxing");
        data.addKeyword("Asmr");
        data.addKeyword("tier list");

        assertEquals(Arrays.asList("asmr", "tier list", "unboxing"), data.getKeywords());
    }

    @Test
    public void keywordsSurviveRestart() {
        KeywordFilterData data = getData();

        data.addKeyword("reaction");
        data.addKeyword("Tier List");
        data.addKeyword("null"); // a word, not a missing value
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        KeywordFilterData restored = getData();

        assertEquals(Arrays.asList("null", "reaction", "tier list"), restored.getKeywords());
        assertTrue(restored.isHidden("My tier list"));
        assertTrue(restored.isHidden("REACTION"));
    }

    @Test
    public void aListOfKeywordsIsAddedAndSaved() {
        KeywordFilterData data = getData();

        data.addKeyword("asmr");
        data.addKeywords(Arrays.asList("Prank", "asmr", "!!!", "tier list"));
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        KeywordFilterData restored = getData();

        assertEquals(Arrays.asList("asmr", "prank", "tier list"), restored.getKeywords());
        assertTrue(restored.isHidden("Best PRANK ever"));
        assertTrue(restored.isHidden("My tier list"));
    }

    @Test
    public void anEmptyListChangesNothing() {
        KeywordFilterData data = getData();

        data.addKeywords(Arrays.asList("!!!", ""));
        data.addKeywords(Collections.<String>emptyList());

        assertTrue(data.isEmpty());
    }

    @Test
    public void removingTheLastKeywordIsSaved() {
        KeywordFilterData data = getData();

        data.addKeyword("reaction");
        data.removeKeyword("reaction");
        getPrefs().onAccountChanged(null); // reads the saved values again: what the next start does

        assertTrue(getData().isEmpty());
    }

    @Test
    public void eachAccountHasItsOwnKeywords() {
        AppPrefs prefs = getPrefs();
        KeywordFilterData data = getData();

        prefs.onAccountChanged(TestAccounts.FIRST);
        data.addKeyword("reaction");

        prefs.onAccountChanged(TestAccounts.SECOND);

        // Starts with no keywords, not the other account's
        assertTrue(data.getKeywords().isEmpty());

        data.addKeyword("prank");

        prefs.onAccountChanged(TestAccounts.FIRST);

        assertEquals(Collections.singletonList("reaction"), data.getKeywords());
        assertFalse(data.isHidden("Best prank"));

        prefs.onAccountChanged(TestAccounts.SECOND);

        assertEquals(Collections.singletonList("prank"), data.getKeywords());
        assertTrue(data.isHidden("Best prank"));
    }

    private static void clearSaved() {
        TestAccounts.clearSaved(getPrefs(), DATA_KEY);
        getPrefs().onAccountChanged(null); // reads the cleared values again
    }

    private static AppPrefs getPrefs() {
        return AppPrefs.instance(RuntimeEnvironment.getApplication());
    }

    private static KeywordFilterData getData() {
        return KeywordFilterDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
