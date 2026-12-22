package com.campsite1191.cove.manager;

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint;

import com.campsite1191.cove.di.GeneralDataEntryPoint;

import android.content.Context;

import com.campsite1191.cove.di.PlaylistOrderKeeperEntryPoint;
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.config.prefs.GeneralData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.campsite1191.cove.coroutines.TestFlows;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class PlaylistOrderKeeperTest {
    private static final String ACCOUNT = "one@example.com";
    private static final String OTHER_ACCOUNT = "two@example.com";
    private static final String WATCH_LATER = WatchLaterManager.WATCH_LATER_PLAYLIST_ID;
    private static final String PLAYLIST = "PLclimbing";
    private static final long MINUTE_MS = 60 * 1_000;
    // What happened, in order: "send <playlist> <order>" and "load"
    private final List<String> mEvents = new ArrayList<>();
    private Context mContext;
    private PlaylistOrderKeeper mKeeper;
    private GeneralData mGeneralData;
    private String mAccount = ACCOUNT;
    private boolean mIsSendFailing;

    @Before
    public void setUp() {
        mContext = RuntimeEnvironment.getApplication();
        GlobalPreferencesEntryPoint.from(mContext);
        mGeneralData = GeneralDataEntryPoint.from(mContext);
        mKeeper = PlaylistOrderKeeperEntryPoint.from(mContext);
        mKeeper.setForTesting((playlistId, playlistOrder) -> TestFlows.unit(() -> {
            mEvents.add("send " + playlistId + " " + playlistOrder);

            if (mIsSendFailing) {
                throw new RuntimeException(new IOException("Unable to resolve host"));
            }
        }), () -> mAccount);
    }

    @After
    public void tearDown() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, -1);
        mGeneralData.setPlaylistOrder(PLAYLIST, -1);
    }

    @Test
    public void noOrderPicked_onlyLoads() {
        load(WATCH_LATER);

        assertEquals(Collections.singletonList("load"), mEvents);
    }

    @Test
    public void pickedOrder_isSentBeforeTheLoad() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST);

        load(WATCH_LATER);

        assertEquals(Arrays.asList("send WL 1", "load"), mEvents);
    }

    @Test
    public void reloadSoonAfter_doesNotSendAgain() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST);

        load(WATCH_LATER);
        load(WATCH_LATER);
        mKeeper.setSentTimeForTesting(ACCOUNT, WATCH_LATER, 9 * MINUTE_MS);
        load(WATCH_LATER);

        assertEquals(Arrays.asList("send WL 1", "load", "load", "load"), mEvents);
    }

    @Test
    public void reloadAfterThePeriod_sendsAgain() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST);
        mKeeper.setSentTimeForTesting(ACCOUNT, WATCH_LATER, 11 * MINUTE_MS);

        load(WATCH_LATER);

        assertEquals(Arrays.asList("send WL 1", "load"), mEvents);
    }

    @Test
    public void failedSend_stillLoads_andTheNextLoadSendsAgain() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST);
        mIsSendFailing = true;

        load(WATCH_LATER);
        mIsSendFailing = false;
        load(WATCH_LATER);

        assertEquals(Arrays.asList("send WL 1", "load", "send WL 1", "load"), mEvents);
    }

    @Test
    public void eachAccountAndPlaylist_isSentOnItsOwn() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST);
        mGeneralData.setPlaylistOrder(PLAYLIST, MediaItemService.PLAYLIST_ORDER_PUBLISHED_DATE_OLDER_FIRST);

        load(WATCH_LATER);
        load(PLAYLIST);
        mAccount = OTHER_ACCOUNT;
        load(WATCH_LATER);

        assertEquals(Arrays.asList("send WL 1", "load", "send PLclimbing 5", "load", "send WL 1", "load"), mEvents);
    }

    @Test
    public void signedOut_orNoPlaylist_onlyLoads() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST);

        load(null);
        mAccount = null;
        load(WATCH_LATER);

        assertEquals(Arrays.asList("load", "load"), mEvents);
    }

    @Test
    public void add_sendsTheOrder_removeDoesNot() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST);

        mKeeper.onPlaylistEdited(WATCH_LATER, false);
        assertEquals(Collections.emptyList(), mEvents);

        mKeeper.onPlaylistEdited(WATCH_LATER, true);
        mKeeper.onPlaylistEdited(WATCH_LATER, true);
        load(WATCH_LATER);

        assertEquals(Arrays.asList("send WL 1", "load"), mEvents);
    }

    private void load(String playlistId) {
        TestFlows.collect(mKeeper.beforeLoad(playlistId, TestFlows.fromCallable(() -> mEvents.add("load"))));
    }
}
