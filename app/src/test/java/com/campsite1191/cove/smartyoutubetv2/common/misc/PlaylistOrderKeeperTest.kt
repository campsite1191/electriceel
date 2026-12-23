package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlaylistOrderKeeperEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlaylistOrderKeeperTest {
    // What happened, in order: "send <playlist> <order>" and "load"
    private val mEvents = ArrayList<String>()
    private lateinit var mContext: Context
    private lateinit var mKeeper: PlaylistOrderKeeper
    private lateinit var mGeneralData: GeneralData
    private var mAccount: String? = ACCOUNT
    private var mIsSendFailing = false

    @Before
    fun setUp() {
        mContext = RuntimeEnvironment.getApplication()
        GlobalPreferencesEntryPoint.from(mContext)
        mGeneralData = GeneralDataEntryPoint.from(mContext)
        mKeeper = PlaylistOrderKeeperEntryPoint.from(mContext)
        mKeeper.setForTesting(
            { playlistId, playlistOrder ->
                TestFlows.unit {
                    mEvents.add("send $playlistId $playlistOrder")

                    if (mIsSendFailing) {
                        throw RuntimeException(IOException("Unable to resolve host"))
                    }
                }
            },
            { mAccount },
        )
    }

    @After
    fun tearDown() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, -1)
        mGeneralData.setPlaylistOrder(PLAYLIST, -1)
    }

    @Test
    fun noOrderPicked_onlyLoads() {
        load(WATCH_LATER)

        assertEquals(listOf("load"), mEvents)
    }

    @Test
    fun pickedOrder_isSentBeforeTheLoad() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST)

        load(WATCH_LATER)

        assertEquals(listOf("send WL 1", "load"), mEvents)
    }

    @Test
    fun reloadSoonAfter_doesNotSendAgain() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST)

        load(WATCH_LATER)
        load(WATCH_LATER)
        mKeeper.setSentTimeForTesting(ACCOUNT, WATCH_LATER, 9 * MINUTE_MS)
        load(WATCH_LATER)

        assertEquals(listOf("send WL 1", "load", "load", "load"), mEvents)
    }

    @Test
    fun reloadAfterThePeriod_sendsAgain() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST)
        mKeeper.setSentTimeForTesting(ACCOUNT, WATCH_LATER, 11 * MINUTE_MS)

        load(WATCH_LATER)

        assertEquals(listOf("send WL 1", "load"), mEvents)
    }

    @Test
    fun failedSend_stillLoads_andTheNextLoadSendsAgain() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST)
        mIsSendFailing = true

        load(WATCH_LATER)
        mIsSendFailing = false
        load(WATCH_LATER)

        assertEquals(listOf("send WL 1", "load", "send WL 1", "load"), mEvents)
    }

    @Test
    fun eachAccountAndPlaylist_isSentOnItsOwn() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST)
        mGeneralData.setPlaylistOrder(PLAYLIST, MediaItemService.PLAYLIST_ORDER_PUBLISHED_DATE_OLDER_FIRST)

        load(WATCH_LATER)
        load(PLAYLIST)
        mAccount = OTHER_ACCOUNT
        load(WATCH_LATER)

        assertEquals(listOf("send WL 1", "load", "send PLclimbing 5", "load", "send WL 1", "load"), mEvents)
    }

    @Test
    fun signedOut_orNoPlaylist_onlyLoads() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST)

        load(null)
        mAccount = null
        load(WATCH_LATER)

        assertEquals(listOf("load", "load"), mEvents)
    }

    @Test
    fun add_sendsTheOrder_removeDoesNot() {
        mGeneralData.setPlaylistOrder(WATCH_LATER, MediaItemService.PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST)

        mKeeper.onPlaylistEdited(WATCH_LATER, false)
        assertEquals(emptyList<String>(), mEvents)

        mKeeper.onPlaylistEdited(WATCH_LATER, true)
        mKeeper.onPlaylistEdited(WATCH_LATER, true)
        load(WATCH_LATER)

        assertEquals(listOf("send WL 1", "load"), mEvents)
    }

    private fun load(playlistId: String?) {
        TestFlows.collect(mKeeper.beforeLoad(playlistId, TestFlows.fromCallable { mEvents.add("load") }))
    }

    companion object {
        private const val ACCOUNT = "one@example.com"
        private const val OTHER_ACCOUNT = "two@example.com"
        private val WATCH_LATER = WatchLaterManager.WATCH_LATER_PLAYLIST_ID
        private const val PLAYLIST = "PLclimbing"
        private const val MINUTE_MS = 60 * 1_000L
    }
}
