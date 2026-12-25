package com.campsite1191.cove.manager

import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.coroutines.TestFlowObserver
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rows of Home come in the order of HomeRowsData, and a row let through is never moved by one that comes later
 */
class HomeRowOrdererTest {

    @Test
    fun youTubeRowsComeInYouTubesOrderAfterTheAddedOnes() {
        val orderer = HomeRowOrderer(NONE_HIDDEN, listOf(SUBSCRIPTIONS, Row.youTube()))
        val recommended = row("Recommended", MediaGroup.ROW_KIND_RECOMMENDED)
        val topic = row("AI and more")
        val subscriptions = row("Subscriptions")

        // Held until the added row above them is there
        assertTitles(orderer.addYouTubeRows(listOf(recommended, topic)))
        assertTitles(orderer.addRow(SUBSCRIPTIONS, subscriptions), "Subscriptions", "Recommended", "AI and more")
        assertTitles(orderer.addYouTubeRows(listOf(row("New to you"))), "New to you")
        assertTitles(orderer.completeYouTube())
        assertTrue(orderer.isComplete())
    }

    @Test
    fun everyLoadRowsGoToTheirPlaces() {
        val orderer = HomeRowOrderer(
            NONE_HIDDEN,
            listOf(Row.kind(MediaGroup.ROW_KIND_RECENTLY_UPLOADED), Row.kind(MediaGroup.ROW_KIND_RECOMMENDED), Row.youTube())
        )

        assertTitles(
            orderer.addYouTubeRows(
                listOf(
                    row("Recommended", MediaGroup.ROW_KIND_RECOMMENDED),
                    row("Recently uploaded", MediaGroup.ROW_KIND_RECENTLY_UPLOADED),
                    row("AI and more")
                )
            ),
            "Recently uploaded",
            "Recommended",
            "AI and more"
        )
    }

    /**
     * Watch later comes on a later page: the rows after it in the order wait for it
     */
    @Test
    fun rowsWaitForARowAboveThemOfALaterPage() {
        val orderer = HomeRowOrderer(
            NONE_HIDDEN,
            listOf(Row.kind(MediaGroup.ROW_KIND_RECOMMENDED), Row.kind(MediaGroup.ROW_KIND_WATCH_LATER), Row.youTube())
        )

        assertTitles(
            orderer.addYouTubeRows(listOf(row("Recommended", MediaGroup.ROW_KIND_RECOMMENDED), row("AI and more"))),
            "Recommended"
        )
        assertTitles(
            orderer.addYouTubeRows(listOf(row("Watch later", MediaGroup.ROW_KIND_WATCH_LATER), row("New to you"))),
            "Watch later",
            "AI and more",
            "New to you"
        )
    }

    /**
     * YouTube didn't send Watch later this time: the rows after it come once YouTube's done
     */
    @Test
    fun rowsAfterAMissingRowComeWhenYouTubeIsDone() {
        val orderer = HomeRowOrderer(
            NONE_HIDDEN,
            listOf(Row.kind(MediaGroup.ROW_KIND_RECOMMENDED), Row.kind(MediaGroup.ROW_KIND_WATCH_LATER), Row.youTube(), SUBSCRIPTIONS)
        )

        assertTitles(orderer.addRow(SUBSCRIPTIONS, row("Subscriptions")))
        assertTitles(
            orderer.addYouTubeRows(listOf(row("Recommended", MediaGroup.ROW_KIND_RECOMMENDED), row("AI and more"))),
            "Recommended"
        )
        assertFalse(orderer.isComplete())
        assertTitles(orderer.completeYouTube(), "AI and more", "Subscriptions")
        assertTrue(orderer.isComplete())
    }

    /**
     * Only the first one has the place of the kind: the next one is one of YouTube's rows, in YouTube's order
     */
    @Test
    fun secondRowOfAKindGoesWithYouTubesRows() {
        val orderer = HomeRowOrderer(NONE_HIDDEN, listOf(Row.youTube(), Row.kind(MediaGroup.ROW_KIND_SHOWS)))

        assertTitles(
            orderer.addYouTubeRows(
                listOf(
                    row("Recommended shows", MediaGroup.ROW_KIND_SHOWS),
                    row("AI and more"),
                    row("Podcasts", MediaGroup.ROW_KIND_SHOWS)
                )
            ),
            "AI and more",
            "Podcasts"
        )
        assertTitles(orderer.completeYouTube(), "Recommended shows")
    }

    /**
     * Shorts can come more than once: each one goes to its place, the rows after it wait until YouTube's done
     */
    @Test
    fun everyShortsRowGoesToItsPlace() {
        val orderer = HomeRowOrderer(NONE_HIDDEN, listOf(Row.kind(MediaGroup.ROW_KIND_SHORTS), Row.youTube()))

        assertTitles(orderer.addYouTubeRows(listOf(row("Shorts", MediaGroup.ROW_KIND_SHORTS), row("AI and more"))), "Shorts")
        assertTitles(orderer.addYouTubeRows(listOf(row("More shorts", MediaGroup.ROW_KIND_SHORTS))), "More shorts")
        assertTitles(orderer.completeYouTube(), "AI and more")
    }

    /**
     * Taken out of Home (see HomeRowsData.isYouTubeRowShown): Shorts, and the rows of no kind
     */
    @Test
    fun hiddenRowsAreLeftOut() {
        val hidden = hashSetOf(MediaGroup.ROW_KIND_SHORTS, MediaGroup.ROW_KIND_NONE)
        val orderer = HomeRowOrderer(hidden, listOf(Row.youTube()))

        assertTitles(
            orderer.addYouTubeRows(
                listOf(
                    row("Recommended", MediaGroup.ROW_KIND_RECOMMENDED),
                    row("Shorts", MediaGroup.ROW_KIND_SHORTS),
                    row("AI and more"),
                    row("Recommended shows", MediaGroup.ROW_KIND_SHOWS)
                )
            ),
            "Recommended",
            "Recommended shows"
        )
        assertTitles(orderer.completeYouTube())
    }

    @Test
    fun addedRowWithoutVideosHoldsNothing() {
        val orderer = HomeRowOrderer(NONE_HIDDEN, listOf(CHANNEL, Row.youTube()))

        assertTitles(orderer.addYouTubeRows(listOf(row("Recommended", MediaGroup.ROW_KIND_RECOMMENDED))))
        assertTitles(orderer.addRow(CHANNEL, null), "Recommended")
        // Once only
        assertTitles(orderer.addRow(CHANNEL, row("Channel")))
    }

    @Test
    fun rowsOfAnAddedRowNotInTheOrderAreLeftOut() {
        val orderer = HomeRowOrderer(NONE_HIDDEN, listOf(Row.youTube()))

        assertTitles(orderer.addRow(CHANNEL, row("Channel")))
        assertTitles(orderer.addYouTubeRows(listOf(row("Recommended"))), "Recommended")
    }

    @Test
    fun emptyPagesAndMissingRowsAreSkipped() {
        val orderer = HomeRowOrderer(NONE_HIDDEN, listOf(Row.youTube()))

        assertTitles(orderer.addYouTubeRows(null))
        assertTitles(orderer.addYouTubeRows(listOf(null, row("Recommended"))), "Recommended")
    }

    /**
     * Without YouTube's rows in the order, they're after the others
     */
    @Test
    fun youTubeRowsAreLastWhenNotInTheOrder() {
        val orderer = HomeRowOrderer(NONE_HIDDEN, listOf(SUBSCRIPTIONS))

        assertTitles(orderer.addYouTubeRows(listOf(row("Recommended"))))
        assertTitles(orderer.addRow(SUBSCRIPTIONS, row("Subscriptions")), "Subscriptions", "Recommended")
    }

    @Test
    fun orderedAsTheyComeFromEachSource() {
        val youTube = TestSubject<List<MediaGroup>>()
        val subscriptions = TestSubject<MediaGroup>()
        val observer = TestFlowObserver(
            HomeRowOrderer().order(
                NONE_HIDDEN,
                listOf(SUBSCRIPTIONS, Row.youTube(), CHANNEL),
                youTube
            ) { row -> if (row == SUBSCRIPTIONS) subscriptions else TestFlows.just(row("Channel")) }
        )

        youTube.onNext(listOf(row("Recommended")))
        observer.assertNoValues()

        subscriptions.onNext(row("Subscriptions"))
        youTube.onNext(listOf(row("AI and more")))
        youTube.onComplete()

        observer.assertComplete()
        assertEquals(
            listOf(listOf("Subscriptions", "Recommended"), listOf("AI and more"), listOf("Channel")),
            titles(observer.values())
        )
    }

    /**
     * A channel that's gone, a row that's not there or Subscriptions signed out: the rows after them come
     */
    @Test
    fun addedRowsThatFailAreLeftOut() {
        val empty = Row.channel("UCempty", "Empty")
        val missing = Row.channel("UCmissing", "Missing")
        val observer = TestFlowObserver(
            HomeRowOrderer().order(
                NONE_HIDDEN,
                listOf(SUBSCRIPTIONS, CHANNEL, empty, missing, Row.youTube()),
                TestFlows.just(listOf(row("Recommended")))
            ) { row ->
                when {
                    row == SUBSCRIPTIONS -> TestFlows.error(IllegalStateException("Signed out"))
                    row == empty -> TestFlows.empty()
                    row == missing -> null
                    else -> TestFlows.just(row("Channel"))
                }
            }
        )

        observer.assertComplete()
        assertEquals(listOf("Channel"), titles(observer.values())[0])
        assertEquals(listOf("Channel", "Recommended"), flatTitles(observer.values()))
    }

    /**
     * YouTube's rows failed: the added rows still come, then the error
     */
    @Test
    fun youTubeErrorComesAfterTheAddedRows() {
        val error = IllegalStateException("No Home")
        val youTube: Flow<List<MediaGroup>> = TestFlows.concat(
            TestFlows.just(listOf(row("Recommended"))),
            TestFlows.error(error)
        )
        val subscriptions = TestSubject<MediaGroup>()
        val observer = TestFlowObserver(
            HomeRowOrderer().order(
                NONE_HIDDEN,
                listOf(Row.youTube(), SUBSCRIPTIONS),
                youTube
            ) { subscriptions }
        )

        observer.assertNoErrors()
        assertEquals(listOf("Recommended"), flatTitles(observer.values()))

        subscriptions.onNext(row("Subscriptions"))

        observer.assertError(error)
        assertEquals(listOf("Recommended", "Subscriptions"), flatTitles(observer.values()))
    }

    private fun assertTitles(rows: List<MediaGroup>, vararg titles: String) {
        assertEquals(titles.toList(), titles(rows))
    }

    private fun titles(rows: List<MediaGroup>): List<String?> {
        val result = ArrayList<String?>()

        for (row in rows) {
            result.add(row.title)
        }

        return result
    }

    private fun titles(emissions: Iterable<List<MediaGroup>>): List<List<String?>> {
        val result = ArrayList<List<String?>>()

        for (rows in emissions) {
            result.add(titles(rows))
        }

        return result
    }

    private fun flatTitles(emissions: Iterable<List<MediaGroup>>): List<String?> {
        val result = ArrayList<String?>()

        for (rows in emissions) {
            result.addAll(titles(rows))
        }

        return result
    }

    private fun row(title: String): MediaGroup = row(title, MediaGroup.ROW_KIND_NONE)

    private fun row(title: String, rowKind: Int): MediaGroup = TestMediaGroup(title, rowKind)

    private class TestMediaGroup(private val mTitle: String, private val mRowKind: Int) : MediaGroup {
        override val type: Int
            get() = MediaGroup.TYPE_HOME

        override val mediaItems: List<MediaItem?>?
            get() = emptyList()

        override val title: String
            get() = mTitle

        override val channelId: String?
            get() = null

        override val params: String?
            get() = null

        override val reloadPageKey: String?
            get() = null

        override val nextPageKey: String?
            get() = null

        override val channelUrl: String?
            get() = null

        override fun isEmpty(): Boolean = false

        override val topic: Int
            get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean
            get() = false

        override val isSearchTopicRow: Boolean
            get() = false

        override val rowKind: Int
            get() = mRowKind

        override val filteredVideoCount: Int
            get() = 0
    }

    private companion object {
        private val SUBSCRIPTIONS = Row.subscriptions()
        private val CHANNEL = Row.channel("UCchannel", "Channel")
        private val NONE_HIDDEN: Set<Int> = emptySet()
    }
}
