package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HomeRowsDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class HomeRowsDataTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        getPrefs().onAccountChanged(null) // the anonymous account
        TestAccounts.clearSaved(getPrefs(), HomeRowsData.HOME_ROWS_DATA)
        // YouTube's rows only, as the tests of the order and the added rows expect. The fresh install defaults are in their test.
        getPrefs().setProfileData(
            HomeRowsData.HOME_ROWS_DATA,
            Helpers.mergeData(Helpers.mergeList(listOf(Row.youTube())))
        )
        getData().onProfileChanged()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        TestAccounts.clearSaved(getPrefs(), HomeRowsData.HOME_ROWS_DATA)
        getData().onProfileChanged()
    }

    @Test
    fun youTubesRowsInYouTubesOrderByDefault() {
        val data = getData()

        assertEquals(listOf(Row.youTube()), data.getRows())
        assertTrue(data.isDefault)
        assertFalse(data.isYouTubeOrdered())
        assertFalse(data.isSubscriptionsAdded())
        assertFalse(data.isChannelAdded("UCfirst"))
        assertFalse(data.isChannelAdded(null))
    }

    /**
     * The rows picked for a fresh install: the Subscriptions feed above YouTube's rows, top channels hidden
     */
    @Test
    fun freshInstallHasSubscriptionsAboveYouTubeAndTopChannelsHidden() {
        TestAccounts.clearSaved(getPrefs(), HomeRowsData.HOME_ROWS_DATA)
        getData().onProfileChanged()

        val data = getData()

        assertEquals(listOf(Row.subscriptions(), Row.youTube()), data.getRows())
        assertEquals(setOf(MediaGroup.ROW_KIND_TOP_CHANNELS), data.getHiddenKinds())
        assertTrue(data.isSubscriptionsAdded())
        assertFalse(data.isDefault)
    }

    /**
     * At the top, after the ones added before, in the order added
     */
    @Test
    fun addedRowsGoToTheTop() {
        val data = getData()

        data.addChannel("UCfirst", "First")
        data.setSubscriptionsAdded(true)
        data.addChannel("UCsecond", "Second")

        assertEquals(
            listOf(Row.channel("UCfirst", null), Row.subscriptions(), Row.channel("UCsecond", null), Row.youTube()),
            data.getRows()
        )
        assertTrue(data.isChannelAdded("UCfirst"))
        assertTrue(data.isSubscriptionsAdded())
        assertFalse(data.isDefault)
    }

    /**
     * Moved below YouTube's rows, the next ones still go to the top
     */
    @Test
    fun addedRowsGoAboveYouTubesRows() {
        val data = getData()

        data.setSubscriptionsAdded(true)
        data.moveRow(Row.subscriptions(), 1)
        data.addChannel("UCfirst", "First")

        assertEquals(listOf(Row.channel("UCfirst", null), Row.youTube(), Row.subscriptions()), data.getRows())
    }

    @Test
    fun addedAgainKeepsItsPlaceWithTheNewTitle() {
        val data = getData()

        data.addChannel("UCfirst", "First")
        data.addChannel("UCsecond", "Second")
        data.addChannel("UCfirst", "Renamed")

        val rows = data.getRows()
        assertEquals(listOf(Row.channel("UCfirst", null), Row.channel("UCsecond", null), Row.youTube()), rows)
        assertEquals("Renamed", rows[0].title)
    }

    @Test
    fun addedRowsAreRemoved() {
        val data = getData()

        data.addChannel("UCfirst", "First")
        data.setSubscriptionsAdded(true)
        data.removeChannel("UCfirst")
        data.setSubscriptionsAdded(false)
        data.removeChannel(null)

        assertTrue(data.isDefault)
    }

    /**
     * A subscription group is a row of its own: not a channel with the same id
     */
    @Test
    fun channelGroupsAreAddedAndRemoved() {
        val data = getData()

        data.addChannel("UCfirst", "First")
        data.addChannelGroup("group1", "Music")
        data.addChannelGroup("group1", "Music again")
        data.addChannelGroup(null, "No id")

        assertEquals(listOf(Row.channel("UCfirst", null), Row.channelGroup("group1", null), Row.youTube()), data.getRows())
        assertEquals("Music", data.getRows()[1].title)
        assertTrue(data.isChannelGroupAdded("group1"))
        assertFalse(data.isChannelGroupAdded("UCfirst"))
        assertFalse(data.isChannelAdded("group1"))
        assertFalse(data.isChannelGroupAdded(null))

        data.removeChannel("group1")
        assertTrue(data.isChannelGroupAdded("group1"))

        data.removeChannelGroup("group1")
        data.removeChannelGroup(null)
        assertEquals(listOf(Row.channel("UCfirst", null), Row.youTube()), data.getRows())
    }

    /**
     * YouTube's rows aren't removed, they can only be moved
     */
    @Test
    fun youTubesRowsStay() {
        val data = getData()

        data.orderYouTubeRows()
        data.remove(Row.youTube())
        data.remove(Row.kind(MediaGroup.ROW_KIND_RECOMMENDED))

        assertEquals(DEFAULT_ORDER, data.getRows())
    }

    @Test
    fun youTubesRowsGetPlacesOfTheirOwnWhereYouTubesRowsWere() {
        val data = getData()

        data.setSubscriptionsAdded(true)
        data.orderYouTubeRows()
        data.orderYouTubeRows() // once

        val expected = ArrayList<Row>()
        expected.add(Row.subscriptions())
        expected.addAll(DEFAULT_ORDER)
        assertEquals(expected, data.getRows())
        assertTrue(data.isYouTubeOrdered())
    }

    @Test
    fun backToYouTubesOrderKeepsTheAddedRowsInPlace() {
        val data = getData()

        data.addChannel("UCfirst", "First")
        data.orderYouTubeRows()
        data.moveRow(Row.channel("UCfirst", null), DEFAULT_ORDER.size) // below YouTube's rows
        data.resetYouTubeOrder()

        assertEquals(listOf(Row.youTube(), Row.channel("UCfirst", null)), data.getRows())
        assertFalse(data.isYouTubeOrdered())
    }

    @Test
    fun movedToItsPlace() {
        val data = getData()

        data.orderYouTubeRows()
        data.moveRow(Row.kind(MediaGroup.ROW_KIND_WATCH_LATER), 0)
        data.moveRow(Row.youTube(), 2)
        // Not there, or no such place: nothing
        data.moveRow(Row.subscriptions(), 0)
        data.moveRow(Row.kind(MediaGroup.ROW_KIND_SHOWS), 20)
        data.moveRow(Row.kind(MediaGroup.ROW_KIND_SHOWS), -1)

        val rows = data.getRows()
        assertEquals(Row.kind(MediaGroup.ROW_KIND_WATCH_LATER), rows[0])
        assertEquals(Row.kind(MediaGroup.ROW_KIND_RECOMMENDED), rows[1])
        assertEquals(Row.youTube(), rows[2])
        assertEquals(Row.kind(MediaGroup.ROW_KIND_RECENTLY_UPLOADED), rows[3])
        assertEquals(DEFAULT_ORDER.size, rows.size)
    }

    /**
     * As the list put in order with the remote gives them (see MainUISettingsPresenter.showHomeRowsOrder)
     */
    @Test
    fun putInANewOrder() {
        val data = getData()

        data.addChannel("UCfirst", "First")
        data.setSubscriptionsAdded(true)
        data.setRows(listOf(Row.youTube(), Row.subscriptions(), Row.channel("UCfirst", "First")))

        assertEquals(listOf(Row.youTube(), Row.subscriptions(), Row.channel("UCfirst", null)), data.getRows())

        getData().onProfileChanged()

        assertEquals(listOf(Row.youTube(), Row.subscriptions(), Row.channel("UCfirst", null)), getData().getRows())
    }

    /**
     * A row was removed since the order was read, or it's there twice: the order isn't of these rows
     */
    @Test
    fun newOrderOfOtherRowsIsLeftOut() {
        val data = getData()

        data.addChannel("UCfirst", "First")
        data.setRows(listOf(Row.youTube(), Row.subscriptions()))
        data.setRows(listOf(Row.youTube(), Row.channel("UCfirst", null), Row.youTube()))
        data.setRows(null)

        assertEquals(listOf(Row.channel("UCfirst", null), Row.youTube()), data.getRows())
    }

    /**
     * The order of the rows in Home: the ones taken out come after them, in their order
     */
    @Test
    fun rowsNotInTheNewOrderComeAfterIt() {
        val data = getData()

        data.orderYouTubeRows()
        data.setYouTubeRowShown(MediaGroup.ROW_KIND_SHOWS, false)
        data.setRows(listOf(Row.kind(MediaGroup.ROW_KIND_SHORTS), Row.youTube()))

        val rows = data.getRows()
        assertEquals(Row.kind(MediaGroup.ROW_KIND_SHORTS), rows[0])
        assertEquals(Row.youTube(), rows[1])
        assertEquals(Row.kind(MediaGroup.ROW_KIND_RECOMMENDED), rows[2])
        assertEquals(Row.kind(MediaGroup.ROW_KIND_SHOWS), rows[6])
        assertEquals(DEFAULT_ORDER.size, rows.size)
    }

    @Test
    fun youTubeRowsAreTakenOutOfHome() {
        val data = getData()

        data.setYouTubeRowShown(MediaGroup.ROW_KIND_SHORTS, false)
        data.setYouTubeRowShown(MediaGroup.ROW_KIND_NONE, false)

        assertFalse(data.isYouTubeRowShown(MediaGroup.ROW_KIND_SHORTS))
        assertFalse(data.isShown(Row.youTube()))
        assertTrue(data.isYouTubeRowShown(MediaGroup.ROW_KIND_RECOMMENDED))
        assertTrue(data.isShown(Row.subscriptions()))
        // Not as YouTube shows it anymore
        assertFalse(data.isDefault)

        getData().onProfileChanged()

        assertEquals(hashSetOf(MediaGroup.ROW_KIND_SHORTS, MediaGroup.ROW_KIND_NONE), getData().getHiddenKinds())

        getData().setYouTubeRowShown(MediaGroup.ROW_KIND_SHORTS, true)
        getData().setYouTubeRowShown(MediaGroup.ROW_KIND_NONE, true)

        assertTrue(getData().isDefault)
    }

    @Test
    fun keptWhenTheAppIsStartedAgain() {
        val data = getData()

        data.addChannel("UCfirst", "First | of all")
        data.setSubscriptionsAdded(true)
        data.addChannelGroup("group1", "Music | live")
        data.orderYouTubeRows()
        data.moveRow(Row.youTube(), 0)
        val rows = data.getRows()

        getData().onProfileChanged()

        assertEquals(rows, getData().getRows())
        assertEquals("First | of all", getData().getRows()[1].title)
        assertEquals("Music | live", getData().getRows()[3].title)
        assertEquals("group1", getData().getRows()[3].channelGroupId)
    }

    @Test
    fun eachAccountHasItsOwn() {
        val prefs = getPrefs()
        val data = getData()

        prefs.onAccountChanged(TestAccounts.FIRST)
        data.addChannel("UCfirst", "First")

        prefs.onAccountChanged(TestAccounts.SECOND)
        // A fresh account: the Subscriptions feed is added by default
        assertFalse(data.isDefault)
        assertTrue(data.isSubscriptionsAdded())

        prefs.onAccountChanged(TestAccounts.FIRST)
        assertEquals(listOf(Row.subscriptions(), Row.channel("UCfirst", null), Row.youTube()), data.getRows())

        prefs.onAccountChanged(TestAccounts.SECOND)
        assertEquals(listOf(Row.subscriptions(), Row.youTube()), data.getRows())
    }

    /**
     * A row of another version, or broken: left out. YouTube's rows are always there.
     */
    @Test
    fun unreadableRowsAreLeftOut() {
        getPrefs().setProfileData(
            HomeRowsData.HOME_ROWS_DATA,
            Helpers.mergeData(
                Helpers.mergeList(
                    listOf(
                        Row.subscriptions().toString(),
                        Helpers.mergeObj(9, 0, null, null),
                        Helpers.mergeObj(3, 0, null, "No id"),
                        Helpers.mergeObj(4, 0, null, "No group id", null),
                        Helpers.mergeObj(4, 0, null, "Saved before groups"),
                        "broken",
                        Row.subscriptions().toString()
                    )
                )
            )
        )
        getData().onProfileChanged()

        assertEquals(listOf(Row.subscriptions(), Row.youTube()), getData().getRows())
    }

    /**
     * Saved before subscription groups could be added: without the group id
     */
    @Test
    fun rowsSavedBeforeChannelGroupsAreRead() {
        getPrefs().setProfileData(HomeRowsData.HOME_ROWS_DATA, Helpers.mergeData(Helpers.mergeList(listOf(Helpers.mergeObj(3, 0, "UCfirst", "First"), Helpers.mergeObj(2, 0, null, null), Helpers.mergeObj(0, 0, null, null)))))
        getData().onProfileChanged()

        assertEquals(listOf(Row.channel("UCfirst", null), Row.subscriptions(), Row.youTube()), getData().getRows())
        assertEquals("First", getData().getRows()[0].title)
    }

    /**
     * A group row by an id the group had before takes its id now (see ChannelGroupServiceWrapper.normalizeReferences): two rows
     * of one group become one, a row of a group not found stays, and it's saved
     */
    @Test
    fun groupRowsTakeTheGroupsIdsNow() {
        val data = getData()
        data.addChannelGroup("Ab12Cd34Ef56", "Music")
        data.addChannelGroup("t-1111111111111111", "Climbing")
        data.addChannelGroup("Gh78Ij90Kl12", "Music")
        data.addChannelGroup("Mn34Op56Qr78", "Removed")

        val ids = HashMap<String, String>()
        ids["Ab12Cd34Ef56"] = "t-2222222222222222"
        ids["Gh78Ij90Kl12"] = "t-2222222222222222"
        ids["t-1111111111111111"] = "t-1111111111111111"
        data.normalizeChannelGroupIds { id -> ids[id] ?: id }

        val expected = listOf(
            Row.channelGroup("t-2222222222222222", null),
            Row.channelGroup("t-1111111111111111", null),
            Row.channelGroup("Mn34Op56Qr78", null),
            Row.youTube()
        )
        assertEquals(expected, data.getRows())
        assertEquals("Music", data.getRows()[0].title)

        getData().onProfileChanged()

        assertEquals(expected, getData().getRows())
    }

    companion object {
        private val DEFAULT_ORDER = listOf(
            Row.kind(MediaGroup.ROW_KIND_RECOMMENDED), Row.kind(MediaGroup.ROW_KIND_RECENTLY_UPLOADED),
            Row.kind(MediaGroup.ROW_KIND_CONTINUE_WATCHING), Row.kind(MediaGroup.ROW_KIND_WATCH_LATER), Row.kind(MediaGroup.ROW_KIND_SHOWS),
            Row.kind(MediaGroup.ROW_KIND_TOP_CHANNELS), Row.kind(MediaGroup.ROW_KIND_SEARCH_TOPICS), Row.kind(MediaGroup.ROW_KIND_SHORTS),
            Row.youTube()
        )

        private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

        private fun getData(): HomeRowsData = HomeRowsDataEntryPoint.from(RuntimeEnvironment.getApplication())
    }
}
