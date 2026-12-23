package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.KeywordFilterData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.KeywordFilterDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class KeywordFilterTest {
    private lateinit var mData: KeywordFilterData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        GlobalPreferencesEntryPoint.from(context)
        mData = KeywordFilterDataEntryPoint.from(context)
        clearKeywords()
    }

    @After
    fun tearDown() {
        clearKeywords()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun wordsAreLowerCaseWithoutPunctuation() {
        assertEquals(
            listOf("live", "the", "big", "match", "2024", "shorts"),
            KeywordFilter.getWords("LIVE: The Big Match (2024) #shorts")
        )
        assertEquals(emptyList<String>(), KeywordFilter.getWords(null))
        assertEquals(emptyList<String>(), KeywordFilter.getWords(" !? - "))
    }

    @Test
    fun apostropheStaysInsideTheWord() {
        assertEquals(listOf("don't", "stop"), KeywordFilter.getWords("Don’t Stop"))
        assertEquals(listOf("don't", "stop"), KeywordFilter.getWords("don't stop"))
        assertEquals(listOf("rock", "n", "roll"), KeywordFilter.getWords("rock 'n' roll"))
    }

    @Test
    fun wordsOfOtherAlphabets() {
        assertEquals(listOf("café", "straße", "видео"), KeywordFilter.getWords("Café Straße — Видео"))
    }

    @Test
    fun keywordIsNormalized() {
        assertEquals("tier list", KeywordFilter.normalize("  Tier-List! "))
        assertEquals("reaction", KeywordFilter.normalize("#Reaction"))
        assertNull(KeywordFilter.normalize("!!!"))
        assertNull(KeywordFilter.normalize(null))
    }

    @Test
    fun aListIsSplitIntoKeywords() {
        assertEquals(
            listOf("funny cats", "asmr", "tier list"),
            KeywordFilter.splitKeywords("Funny cats, ASMR; Tier-List!")
        )
        assertEquals(
            listOf("keyword 1", "keyword xyz 2", "abc 3"),
            KeywordFilter.splitKeywords("Keyword 1\nKeyword xyz 2\r\nabc 3\n")
        )
    }

    @Test
    fun otherAlphabetsCommasSplitTheList() {
        assertEquals(listOf("猫", "犬", "鳥", "魚"), KeywordFilter.splitKeywords("猫，犬、鳥；魚"))
        assertEquals(listOf("قطط", "كلاب", "طيور"), KeywordFilter.splitKeywords("قطط، كلاب؛ طيور"))
    }

    @Test
    fun aListSkipsEmptyAndRepeatedKeywords() {
        assertEquals(listOf("a", "b"), KeywordFilter.splitKeywords(" a,, !!! ,b; A ,\n\n"))
        assertEquals(emptyList<String>(), KeywordFilter.splitKeywords(" , ;\n"))
        assertEquals(emptyList<String>(), KeywordFilter.splitKeywords(null))
    }

    @Test
    fun aKeywordWithoutSeparatorsIsOneKeyword() {
        assertEquals(listOf("tier list"), KeywordFilter.splitKeywords("  Tier-List! "))
    }

    @Test
    fun titleWordsAreUniqueInTheTitleOrder() {
        assertEquals(listOf("the", "cat", "and", "dog"), KeywordFilter.getTitleWords("The cat and THE dog"))
    }

    @Test
    fun feedWordsAreUniqueWithoutCaseAndSorted() {
        assertEquals(
            listOf("a", "b", "live", "z"),
            KeywordFilter.getUniqueWords(listOf("Z live", "LIVE b", "a Live"))
        )
        assertEquals(emptyList<String>(), KeywordFilter.getUniqueWords(ArrayList()))
    }

    @Test
    fun wholeWordsAreHidden() {
        mData.addKeyword("live")

        assertTrue(mData.isHidden("LIVE: the match"))
        assertTrue(mData.isHidden("Watch it live!"))
        assertFalse(mData.isHidden("Delivery day"))
        assertFalse(mData.isHidden("Lives of the stars"))
        assertFalse(mData.isHidden(null))
    }

    @Test
    fun phraseNeedsItsWordsTogether() {
        mData.addKeyword("tier list")

        assertTrue(mData.isHidden("My Tier-List of games"))
        assertTrue(mData.isHidden("TIER LIST"))
        assertFalse(mData.isHidden("A list of every tier"))
        assertFalse(mData.isHidden("Tier one list"))
    }

    /**
     * Typed or said, a few words are one keyword
     */
    @Test
    fun typedOrSaidWordsAreOneKeyword() {
        assertTrue(mData.addKeyword("Funny cats"))

        assertEquals(listOf("funny cats"), mData.getKeywords())
        assertTrue(mData.isHidden("Top 10 FUNNY CATS of 2024"))
        assertFalse(mData.isHidden("Funny dogs and cats"))
        assertFalse(mData.isHidden("Cats being funny"))
    }

    @Test
    fun wordsAreGroupedByLetter() {
        val groups: Map<String, List<String>> = KeywordFilter.groupByLetter(
            listOf("2024", "apple", "avocado", "banana", "église", "zebra", "видео")
        )

        assertEquals(listOf("#", "A", "B", "E", "Z", "В"), ArrayList(groups.keys))
        assertEquals(listOf("apple", "avocado"), groups["A"])
        assertEquals(listOf("église"), groups["E"])
        assertEquals(listOf("2024"), groups["#"])
    }

    @Test
    fun letterKeepsASingleCharacter() {
        assertEquals("ß", KeywordFilter.getLetter("ßtest"))
        assertEquals("#", KeywordFilter.getLetter("1st"))
        assertEquals("C", KeywordFilter.getLetter("ça"))
    }

    @Test
    fun keywordsAreKeptOnce() {
        assertTrue(mData.addKeyword("Reaction"))
        assertFalse(mData.addKeyword("reaction"))
        assertFalse(mData.addKeyword("#REACTION"))
        assertFalse(mData.addKeyword("?!"))

        assertEquals(listOf("reaction"), mData.getKeywords())
        assertTrue(mData.containsKeyword("REACTION"))
    }

    @Test
    fun removedKeywordShowsTheVideosAgain() {
        mData.addKeyword("prank")
        assertTrue(mData.isHidden("Best prank ever"))

        mData.removeKeyword("PRANK")

        assertFalse(mData.isHidden("Best prank ever"))
        assertTrue(mData.isEmpty)
    }

    @Test
    fun videosWithKeywordAreHiddenFromFeeds() {
        mData.addKeyword("reaction")

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("hidden", "My Reaction to the trailer"))
        home.add(createVideo("shown", "The trailer"))

        assertEquals(1, home.getSize())
        assertEquals("shown", home.get(0)!!.videoId)

        val search = VideoGroup.from(ArrayList<Video>())
        search.setType(MediaGroup.TYPE_SEARCH)
        search.add(createVideo("hidden", "Reaction"))

        assertEquals(0, search.getSize())
    }

    @Test
    fun deArrowTitleIsCheckedToo() {
        mData.addKeyword("reaction")

        val video = createVideo("hidden", "You won't believe this")
        video.deArrowTitle = "Reaction to the new phone"

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(video)

        assertEquals(0, home.getSize())
    }

    /**
     * The title the card shows with Unlocalized titles on, as its channel wrote it (see UnlocalizedTitleProcessor)
     */
    @Test
    fun unlocalizedTitleIsCheckedToo() {
        mData.addKeyword("reaction")

        val video = createVideo("hidden", "Ce téléphone change tout")
        video.unlocalizedTitle = "Reaction to the new phone"

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(video)

        assertEquals(0, home.getSize())
    }

    @Test
    fun listsTheUserMadeAreNotFiltered() {
        mData.addKeyword("reaction")

        val history = createGroup(MediaGroup.TYPE_HISTORY)
        history.add(createVideo("kept", "My reaction"))

        val queue = createGroup(MediaGroup.TYPE_PLAYBACK_QUEUE)
        queue.add(createVideo("kept", "My reaction"))

        assertEquals(1, history.getSize())
        assertEquals(1, queue.getSize())
    }

    @Test
    fun cardsWithoutVideoAreNotFiltered() {
        mData.addKeyword("reaction")

        val playlist = createVideo(null, "Reaction videos")
        playlist.playlistId = "PL1"

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(playlist)

        assertEquals(1, home.getSize())
    }

    @Test
    fun supportedSections() {
        assertTrue(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_HOME))
        assertTrue(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_SEARCH))
        assertTrue(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_SUBSCRIPTIONS))
        assertTrue(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_SUGGESTIONS))
        assertTrue(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_CHANNELS))
        assertTrue(KeywordFilter.isSupportedSection(AiSListManager.SECTION_CHANNEL_PAGE))
        assertFalse(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_HISTORY))
        assertFalse(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_PLAYLISTS))
        assertFalse(KeywordFilter.isSupportedSection(AiSListFilterData.SECTION_WATCH_LATER))
        assertFalse(KeywordFilter.isSupportedSection(-1))
    }

    @Test
    fun commonKeywordsAreNormalized() {
        for (keyword in KeywordFilter.COMMON_KEYWORDS) {
            assertEquals(keyword, KeywordFilter.normalize(keyword))
        }
    }

    private fun clearKeywords() {
        for (keyword in mData.getKeywords()) {
            mData.removeKeyword(keyword)
        }
    }

    private fun createGroup(type: Int): VideoGroup =
        VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

    private fun createVideo(videoId: String?, title: String?): Video {
        val video = Video()
        video.videoId = videoId
        video.title = title
        return video
    }
}
