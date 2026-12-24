package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.CategoryFilterDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.FileHelpers
import java.io.File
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
class VideoCategoryManagerTest {
    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, false)
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, false)
        setHidden(MediaServiceData.CONTENT_SPORTS_HOME, false)
        setHidden(MediaServiceData.CONTENT_NEWS_HOME, false)
        setHidden(MediaServiceData.CONTENT_TECH_HOME, false)
        setHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING, false)
        // Home categories are hidden only with the user's own key
        MediaServiceData.instance().dataApiKey = "key"

        val manager = VideoCategoryEntryPoint.from(context)
        manager.setCategoryForTesting(MUSIC_ID, "Music")
        manager.setCategoryForTesting(GAMING_ID, "Gaming")
        manager.setCategoryForTesting(NO_CATEGORY_ID, "")
        manager.setCategoryForTesting(TECH_ID, "Science & Technology")
        manager.setCategoryForTesting(MUSIC_ID + 2, "Music")
        manager.setCategoryForTesting(GAMING_ID + 2, "Gaming")
        manager.setCategoryForTesting(SPORTS_ID, "Sports")
        manager.setCategoryForTesting(NEWS_ID, "News & Politics")
        manager.setCategoryForTesting(MUSIC_MIX_ID, "People & Blogs", listOf("Electronic_music", "Music"))
        manager.setCategoryForTesting(GAME_VLOG_ID, "People & Blogs", listOf("Video_game_culture", "Action_game"))
        manager.setCategoryForTesting(VLOG_ID, "People & Blogs", listOf("Lifestyle_(sociology)"))
        manager.setCategoryForTesting(PLAYER_VLOG_ID, "People & Blogs")
        manager.setCategoryForTesting(AI_ID, "Science & Technology", listOf("Video_game_culture"))
        manager.setCategoryForTesting(NO_TOPICS_ID, "Entertainment", emptyList())
    }

    @After
    fun tearDown() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, false)
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, false)
        setHidden(MediaServiceData.CONTENT_SPORTS_HOME, false)
        setHidden(MediaServiceData.CONTENT_NEWS_HOME, false)
        setHidden(MediaServiceData.CONTENT_TECH_HOME, false)
        setHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING, false)
        MediaServiceData.instance().dataApiKey = null
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun videoWithHiddenTopicIsHiddenWhateverItsCategory() {
        var home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo(MUSIC_MIX_ID))
        assertEquals(1, home.getSize())

        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        home = createGroup(MediaGroup.TYPE_HOME)

        home.add(createVideo(MUSIC_MIX_ID))
        home.add(createVideo(GAME_VLOG_ID))
        home.add(createVideo(VLOG_ID))

        assertEquals(2, home.getSize())
        assertFalse(contains(home, MUSIC_MIX_ID))
    }

    @Test
    fun eachToggleMatchesItsOwnTopic() {
        val manager = getManager()
        val contents = intArrayOf(
            MediaServiceData.CONTENT_MUSIC_HOME,
            MediaServiceData.CONTENT_GAMING_HOME,
            MediaServiceData.CONTENT_SPORTS_HOME,
            MediaServiceData.CONTENT_NEWS_HOME,
            MediaServiceData.CONTENT_TECH_HOME
        )
        val topics = arrayOf("Music", "Video_game_culture", "Sport", "Politics", "Technology")

        for (i in contents.indices) {
            for (j in topics.indices) {
                setHidden(contents[i], true)
                assertEquals("${contents[i]} ${topics[j]}", i == j, manager.isHidden("People & Blogs", listOf(topics[j])))
                setHidden(contents[i], false)
            }
        }

        // Only the parent topics: sub-genres and look-alikes don't match on their own
        setHidden(MediaServiceData.CONTENT_SPORTS_HOME, true)
        setHidden(MediaServiceData.CONTENT_NEWS_HOME, true)
        assertFalse(manager.isHidden("People & Blogs", listOf("Sports_game", "Society")))
    }

    @Test
    fun rowRulesCountTopicMatches() {
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        val manager = getManager()

        // A game genre row whose gaming videos are all People & Blogs
        assertTrue(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, GAME_VLOG_ID, GAMING_ID, VLOG_ID)))
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, GAME_VLOG_ID, VLOG_ID, TECH_ID)))
    }

    @Test
    fun videosWithoutTopicsAreLookedUpOnceWithKey() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        val manager = getManager()
        val row = TestMediaGroup(
            MediaGroup.TYPE_HOME,
            MediaGroup.TOPIC_NONE,
            PLAYER_VLOG_ID,
            MUSIC_MIX_ID,
            MUSIC_ID,
            UNKNOWN_ID
        )

        // Without a key nothing is looked up
        MediaServiceData.instance().dataApiKey = null
        assertEquals(emptyList<String>(), manager.getUnknownVideoIdsForTesting(row))

        MediaServiceData.instance().dataApiKey = "key"

        // The player found its category, the topics are missing. The music video is hidden by its category anyway.
        assertEquals(listOf(UNKNOWN_ID, PLAYER_VLOG_ID), manager.getUnknownVideoIdsForTesting(row))
        // Not again this session (e.g. the key is out of quota)
        assertEquals(listOf(UNKNOWN_ID), manager.getUnknownVideoIdsForTesting(row))
    }

    @Test
    fun musicIsTheCategoryOrTheTopic() {
        val manager = getManager()

        // Whatever the Music category filter is set to
        assertTrue(manager.isMusic(MUSIC_ID))
        assertTrue(manager.isMusic(MUSIC_MIX_ID))
        assertFalse(manager.isMusic(VLOG_ID))
        assertFalse(manager.isMusic(GAME_VLOG_ID))
        assertFalse(manager.isMusic(PLAYER_VLOG_ID))
        assertFalse(manager.isMusic(NO_CATEGORY_ID))
        // Music autoplay stops before an unknown video
        assertFalse(manager.isMusic(UNKNOWN_ID))
        assertFalse(manager.isMusic(null))
    }

    @Test
    fun playerVideosWithoutTopicsAreLookedUpOnceForMusic() {
        val manager = getManager()
        val newId = "newVideo"
        val playerMusicId = "playerMusic"
        val playerVlogId = "playerVlogForMusic" // the topic lookup of PLAYER_VLOG_ID is tried by another test
        manager.setCategoryForTesting(playerMusicId, "Music")
        manager.setCategoryForTesting(playerVlogId, "People & Blogs")

        // The unknown ones, then the ones whose category alone isn't music. Once each.
        assertEquals(
            listOf(newId, playerVlogId),
            manager.getUnknownMusicVideoIdsForTesting(playerVlogId, newId, playerMusicId, MUSIC_MIX_ID, VLOG_ID, newId, null)
        )
        // Not again this session (e.g. the key is out of quota)
        assertEquals(listOf(newId), manager.getUnknownMusicVideoIdsForTesting(playerVlogId, newId))
    }

    @Test
    fun nothingIsHiddenWithoutKey() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        MediaServiceData.instance().dataApiKey = null
        val manager = getManager()
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertFalse(VideoCategoryManager.isAvailable())
        assertFalse(manager.isGroupEnabled(MediaGroup.TYPE_HOME))
        assertEquals(4, home.getSize())
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_MUSIC, MUSIC_ID)))
        // The options keep their state: entering a key brings the filter back
        MediaServiceData.instance().dataApiKey = "key"
        assertTrue(manager.isGroupEnabled(MediaGroup.TYPE_HOME))
    }

    @Test
    fun topicsSurviveRestart() {
        val manager = getManager()
        val file: File = manager.getCategoriesFileForTesting()

        manager.saveCategoriesForTesting()
        manager.restoreCategoriesForTesting()

        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        assertTrue(manager.isVideoHidden(MUSIC_MIX_ID, MediaGroup.TYPE_HOME))
        assertTrue(manager.isVideoHidden(MUSIC_ID, MediaGroup.TYPE_HOME))
        assertFalse(manager.isVideoHidden(VLOG_ID, MediaGroup.TYPE_HOME))
        assertEquals("People & Blogs", manager.getCachedCategory(PLAYER_VLOG_ID))

        // Lines saved before the topics existed: video id and category only
        FileHelpers.stringToFile("old\tMusic\nbroken\n\tMusic\n", file)
        manager.restoreCategoriesForTesting()

        assertTrue(manager.isVideoHidden("old", MediaGroup.TYPE_HOME))
        assertNull(manager.getCachedCategory("broken"))
        assertNull(manager.getCachedCategory(MUSIC_MIX_ID))

        // The topic-less old line is looked up again
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, false)
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        assertEquals(
            listOf("old"),
            manager.getUnknownVideoIdsForTesting(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, "old"))
        )
    }

    @Test
    fun nothingIsHiddenWhileTheOptionIsOff() {
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertEquals(4, home.getSize())
    }

    @Test
    fun knownMusicVideoIsHiddenFromHome() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertEquals(3, home.getSize())
        assertFalse(contains(home, MUSIC_ID))
        assertTrue(contains(home, GAMING_ID))
    }

    @Test
    fun knownGamingVideoIsHiddenFromHome() {
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertEquals(3, home.getSize())
        assertFalse(contains(home, GAMING_ID))
        assertTrue(contains(home, MUSIC_ID))
    }

    @Test
    fun bothCategoriesAreHiddenFromHome() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertEquals(2, home.getSize())
    }

    @Test
    fun hiddenCategoriesStayOutsideHome() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)

        for (type in intArrayOf(
            MediaGroup.TYPE_MUSIC,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_SEARCH,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_HISTORY
        )) {
            val group = createGroup(type)
            addVideos(group)
            assertTrue("Group type $type", contains(group, MUSIC_ID))
            assertTrue("Group type $type", contains(group, GAMING_ID))
        }
    }

    @Test
    fun videoWithoutCategoryHasNoCachedCategory() {
        val manager = VideoCategoryEntryPoint.from(RuntimeEnvironment.getApplication())

        assertEquals("Music", manager.getCachedCategory(MUSIC_ID))
        assertNull(manager.getCachedCategory(NO_CATEGORY_ID))
        assertNull(manager.getCachedCategory(UNKNOWN_ID))
    }

    @Test
    fun sportsAndNewsVideosAreHiddenFromHome() {
        setHidden(MediaServiceData.CONTENT_SPORTS_HOME, true)
        setHidden(MediaServiceData.CONTENT_NEWS_HOME, true)
        val home = createGroup(MediaGroup.TYPE_HOME)

        home.add(createVideo(SPORTS_ID))
        home.add(createVideo(NEWS_ID))
        home.add(createVideo(TECH_ID))

        assertEquals(1, home.getSize())
        assertTrue(contains(home, TECH_ID))
    }

    @Test
    fun techVideosAreHiddenWithoutHidingOrdinaryRows() {
        setHidden(MediaServiceData.CONTENT_TECH_HOME, true)
        val home = createGroup(MediaGroup.TYPE_HOME)

        home.add(createVideo(TECH_ID))
        home.add(createVideo(MUSIC_ID))

        assertEquals(1, home.getSize())
        assertFalse(contains(home, TECH_ID))
        // Tech has no row topic: an ordinary row must not match it
        assertFalse(getManager().isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, TECH_ID, MUSIC_ID, GAMING_ID)))
        assertTrue(getManager().isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, TECH_ID)))
    }

    @Test
    fun rowWithHiddenTopicIsHidden() {
        val manager = getManager()
        val musicShelf = TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_MUSIC, TECH_ID)

        assertFalse(manager.isRowHidden(musicShelf))

        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)

        assertTrue(manager.isRowHidden(musicShelf))
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_GAMING, TECH_ID)))
    }

    @Test
    fun rowWithOtherVideosStays() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        val manager = getManager()

        // Only the hidden videos go, however many there are, while two videos or more are left
        assertFalse(
            manager.isRowHidden(
                TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, MUSIC_ID, MUSIC_ID + 2, GAMING_ID, TECH_ID, UNKNOWN_ID)
            )
        )
        assertFalse(
            manager.isRowHidden(
                TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, GAMING_ID, TECH_ID, UNKNOWN_ID, null)
            )
        )
    }

    @Test
    fun rowLeftWithSingleVideoIsHidden() {
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        val manager = getManager()
        // E.g. a game genre row left with one People & Blogs video
        val row = TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, GAMING_ID, GAMING_ID + 2, TECH_ID)

        assertTrue(manager.isRowHidden(row))
        // The top row (Recommended) keeps it
        assertFalse(manager.isRowHidden(row, true))
        // A row that lost nothing stays with its single video
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, TECH_ID)))
    }

    @Test
    fun rowWithOnlyHiddenVideosIsHidden() {
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        val manager = getManager()

        assertTrue(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, GAMING_ID)))
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, MUSIC_ID)))
    }

    @Test
    fun rowWithoutVideosLeftIsHidden() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        val manager = getManager()

        // A music video and a "More music" card (no video id)
        assertTrue(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, MUSIC_ID, null)))
        // Channels only
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, null, null)))
    }

    @Test
    fun rowOutsideHomeIsNeverHidden() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)

        assertFalse(getManager().isRowHidden(TestMediaGroup(MediaGroup.TYPE_MUSIC, MediaGroup.TOPIC_MUSIC, MUSIC_ID)))
    }

    @Test
    fun markedCategoryStaysWithItsMark() {
        setMarked(MediaServiceData.CONTENT_GAMING_HOME, true)
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)
        home.add(createVideo(GAME_VLOG_ID))

        assertEquals(5, home.getSize())
        // By the category or the topic
        assertEquals(1 shl GAMING, getVideo(home, GAMING_ID).categoryMarks)
        assertEquals(1 shl GAMING, getVideo(home, GAME_VLOG_ID).categoryMarks)
        assertEquals(0, getVideo(home, MUSIC_ID).categoryMarks)
        assertEquals(0, getVideo(home, NO_CATEGORY_ID).categoryMarks)
        assertEquals(0, getVideo(home, UNKNOWN_ID).categoryMarks)
    }

    @Test
    fun videoHasEveryMarkOfItsCategoryAndTopics() {
        val gameMusicId = "gameMusic" // a game soundtrack: Gaming, YouTube's topics say music
        getManager().setCategoryForTesting(gameMusicId, "Gaming", listOf("Video_game_culture", "Music"))
        setMarked(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setMarked(MediaServiceData.CONTENT_GAMING_HOME, true)
        setMarked(MediaServiceData.CONTENT_TECH_HOME, true)
        val home = createGroup(MediaGroup.TYPE_HOME)

        home.add(createVideo(gameMusicId))
        home.add(createVideo(AI_ID))

        assertEquals(2, home.getSize())
        assertEquals((1 shl MUSIC) or (1 shl GAMING), getVideo(home, gameMusicId).categoryMarks)
        assertEquals((1 shl GAMING) or (1 shl TECH), getVideo(home, AI_ID).categoryMarks)
        // Copied with the video
        assertEquals((1 shl MUSIC) or (1 shl GAMING), Video.from(getVideo(home, gameMusicId)).categoryMarks)
    }

    @Test
    fun hiddenCategoryWinsOverMarkedOne() {
        setHidden(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setMarked(MediaServiceData.CONTENT_GAMING_HOME, true)
        val gameMusicId = "gameMusicHidden"
        getManager().setCategoryForTesting(gameMusicId, "Gaming", listOf("Video_game_culture", "Music"))
        val home = createGroup(MediaGroup.TYPE_HOME)

        home.add(createVideo(gameMusicId))
        home.add(createVideo(MUSIC_MIX_ID))
        home.add(createVideo(GAMING_ID))

        assertEquals(1, home.getSize())
        assertEquals(1 shl GAMING, getVideo(home, GAMING_ID).categoryMarks)
    }

    @Test
    fun markedCategoryKeepsItsRows() {
        setMarked(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setMarked(MediaServiceData.CONTENT_GAMING_HOME, true)
        val manager = getManager()

        assertTrue(manager.isGroupEnabled(MediaGroup.TYPE_HOME))
        // A music shelf, a row of marked videos only, a row left with one unmarked video
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_MUSIC, MUSIC_ID, TECH_ID)))
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, MUSIC_ID, GAMING_ID)))
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, GAMING_ID, GAMING_ID + 2, TECH_ID)))
        assertFalse(manager.isVideoHidden(MUSIC_ID, MediaGroup.TYPE_HOME))
    }

    @Test
    fun marksStayInHome() {
        setMarked(MediaServiceData.CONTENT_MUSIC_HOME, true)
        setMarked(MediaServiceData.CONTENT_GAMING_HOME, true)

        for (type in intArrayOf(
            MediaGroup.TYPE_MUSIC,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_SEARCH,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_HISTORY
        )) {
            val group = createGroup(type)
            addVideos(group)
            assertEquals("Group type $type", 0, getVideo(group, MUSIC_ID).categoryMarks)
            assertEquals("Group type $type", 0, getVideo(group, GAMING_ID).categoryMarks)
            assertEquals("Group type $type", 0, getManager().getMarks(GAMING_ID, type))
        }
    }

    @Test
    fun nothingIsMarkedWithoutKey() {
        setMarked(MediaServiceData.CONTENT_GAMING_HOME, true)
        MediaServiceData.instance().dataApiKey = null
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertFalse(getManager().isGroupEnabled(MediaGroup.TYPE_HOME))
        assertEquals(0, getVideo(home, GAMING_ID).categoryMarks)
        assertEquals(0, getManager().getMarks(GAMING_ID, MediaGroup.TYPE_HOME))
    }

    @Test
    fun markedCategoryLooksUpTheTopicsOfItsVideos() {
        setMarked(MediaServiceData.CONTENT_MUSIC_HOME, true)
        val manager = getManager()
        val playerMusicId = "playerMusicMarked"
        manager.setCategoryForTesting(playerMusicId, "Music")
        val row = TestMediaGroup(MediaGroup.TYPE_HOME, MediaGroup.TOPIC_NONE, playerMusicId, UNKNOWN_ID)

        // Its topics may add another mark: the category alone doesn't hide it
        assertEquals(listOf(UNKNOWN_ID, playerMusicId), manager.getUnknownVideoIdsForTesting(row))
    }

    @Test
    fun nonGamingVideosAreHiddenFromGaming() {
        setHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING, true)
        val gaming = createGroup(MediaGroup.TYPE_GAMING)

        gaming.add(createVideo(AI_ID))
        gaming.add(createVideo(NO_TOPICS_ID))
        gaming.add(createVideo(VLOG_ID))
        gaming.add(createVideo(GAMING_ID))
        gaming.add(createVideo(GAME_VLOG_ID))
        gaming.add(createVideo(PLAYER_VLOG_ID))
        gaming.add(createVideo(TECH_ID))
        gaming.add(createVideo(UNKNOWN_ID))

        // The ones whose topics say something else. Without topics (or unknown) the video stays.
        assertEquals(5, gaming.getSize())
        assertFalse(contains(gaming, AI_ID))
        assertFalse(contains(gaming, NO_TOPICS_ID))
        assertFalse(contains(gaming, VLOG_ID))
    }

    @Test
    fun gamingIsTheCategoryOrAGameGenre() {
        val genres = arrayOf(
            "Action_game", "Action-adventure_game", "Casual_game", "Music_video_game", "Puzzle_video_game",
            "Racing_video_game", "Role-playing_video_game", "Simulation_video_game", "Sports_game", "Strategy_video_game"
        )

        for (genre in genres) {
            assertFalse(genre, VideoCategoryManager.isNonGaming("People & Blogs", listOf("Video_game_culture", genre)))
        }

        assertFalse(VideoCategoryManager.isNonGaming("Gaming", emptyList()))
        assertFalse(VideoCategoryManager.isNonGaming("Gaming", null))
        // Found by the player: the topics aren't known yet
        assertFalse(VideoCategoryManager.isNonGaming("People & Blogs", null))
        assertTrue(VideoCategoryManager.isNonGaming("Science & Technology", listOf("Video_game_culture")))
        assertTrue(VideoCategoryManager.isNonGaming("Entertainment", emptyList()))
        assertTrue(VideoCategoryManager.isNonGaming("", listOf("Technology")))
    }

    @Test
    fun gamingKeepsItsVideosWhileTheOptionIsOff() {
        // The Home options don't touch Gaming
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        setHidden(MediaServiceData.CONTENT_TECH_HOME, true)
        val manager = getManager()
        val gaming = createGroup(MediaGroup.TYPE_GAMING)

        gaming.add(createVideo(AI_ID))
        gaming.add(createVideo(GAMING_ID))

        assertFalse(manager.isGroupEnabled(MediaGroup.TYPE_GAMING))
        assertEquals(2, gaming.getSize())
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_GAMING, MediaGroup.TOPIC_NONE, AI_ID)))
    }

    @Test
    fun nonGamingOptionStaysInGaming() {
        setHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING, true)
        val manager = getManager()
        val home = createGroup(MediaGroup.TYPE_HOME)

        home.add(createVideo(AI_ID))
        home.add(createVideo(VLOG_ID))

        assertFalse(manager.isGroupEnabled(MediaGroup.TYPE_HOME))
        assertEquals(2, home.getSize())
        assertFalse(manager.isVideoHidden(AI_ID, MediaGroup.TYPE_HOME))
        assertTrue(manager.isVideoHidden(AI_ID, MediaGroup.TYPE_GAMING))
    }

    @Test
    fun gamingRowsFollowTheNonGamingOptionOnly() {
        setHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING, true)
        // A gaming shelf of Gaming stays, whatever Home hides
        setHidden(MediaServiceData.CONTENT_GAMING_HOME, true)
        val manager = getManager()

        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_GAMING, MediaGroup.TOPIC_GAMING, GAMING_ID, GAME_VLOG_ID)))
        // Only the non-gaming videos go while two videos or more are left
        assertFalse(manager.isRowHidden(TestMediaGroup(MediaGroup.TYPE_GAMING, MediaGroup.TOPIC_NONE, AI_ID, GAMING_ID, GAME_VLOG_ID)))
        // A game row left with a single video
        val row = TestMediaGroup(MediaGroup.TYPE_GAMING, MediaGroup.TOPIC_NONE, AI_ID, NO_TOPICS_ID, GAMING_ID)
        assertTrue(manager.isRowHidden(row))
        // The top row (Recommended) keeps it
        assertFalse(manager.isRowHidden(row, true))
    }

    @Test
    fun gamingLooksUpTheTopicsTheCategoryDoesntTell() {
        setHidden(MediaServiceData.CONTENT_NON_GAMING_GAMING, true)
        val manager = getManager()
        val playerGamingId = "playerGaming"
        val playerVlogId = "playerVlogForGaming" // the topic lookup of PLAYER_VLOG_ID is tried by another test
        manager.setCategoryForTesting(playerGamingId, "Gaming")
        manager.setCategoryForTesting(playerVlogId, "People & Blogs")
        val row = TestMediaGroup(
            MediaGroup.TYPE_GAMING,
            MediaGroup.TOPIC_GAMING,
            playerGamingId,
            playerVlogId,
            AI_ID,
            UNKNOWN_ID
        )

        // The Gaming category keeps the video without topics, People & Blogs doesn't tell. A gaming shelf is looked up too.
        assertEquals(listOf(UNKNOWN_ID, playerVlogId), manager.getUnknownVideoIdsForTesting(row))
        // Not again this session (e.g. the key is out of quota)
        assertEquals(listOf(UNKNOWN_ID), manager.getUnknownVideoIdsForTesting(row))

        // Without a key nothing is looked up or hidden
        MediaServiceData.instance().dataApiKey = null
        assertEquals(emptyList<String>(), manager.getUnknownVideoIdsForTesting(row))
        assertFalse(manager.isGroupEnabled(MediaGroup.TYPE_GAMING))
    }

    private fun getManager(): VideoCategoryManager = VideoCategoryEntryPoint.from(RuntimeEnvironment.getApplication())

    /**
     * The categories of Home by their filter (see CategoryFilterData), the non-gaming videos of Gaming in Hide content
     */
    private fun setHidden(content: Int, hide: Boolean) {
        setMode(content, if (hide) SectionFilterData.MODE_HIDE else SectionFilterData.MODE_SHOW)
    }

    private fun setMarked(content: Int, mark: Boolean) {
        setMode(content, if (mark) SectionFilterData.MODE_MARK else SectionFilterData.MODE_SHOW)
    }

    private fun setMode(content: Int, mode: Int) {
        val index = when (content) {
            MediaServiceData.CONTENT_MUSIC_HOME -> MUSIC

            MediaServiceData.CONTENT_GAMING_HOME -> GAMING

            MediaServiceData.CONTENT_SPORTS_HOME -> SPORTS

            MediaServiceData.CONTENT_NEWS_HOME -> NEWS

            MediaServiceData.CONTENT_TECH_HOME -> TECH

            else -> {
                MediaServiceData.instance().setContentHidden(content, mode == SectionFilterData.MODE_HIDE)
                return
            }
        }

        CategoryFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())[index].setMode(mode)
    }

    private fun createGroup(type: Int): VideoGroup = VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

    private fun addVideos(group: VideoGroup) {
        group.add(createVideo(MUSIC_ID))
        group.add(createVideo(GAMING_ID))
        group.add(createVideo(NO_CATEGORY_ID))
        group.add(createVideo(UNKNOWN_ID))
    }

    private fun createVideo(videoId: String?): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        return video
    }

    private inner class TestMediaGroup(type: Int, topic: Int, vararg videoIds: String?) : MediaGroup {
        private val mType = type
        private val mTopic = topic
        private val mItems = ArrayList<MediaItem?>()

        init {
            for (videoId in videoIds) {
                mItems.add(SimpleMediaItem.from(createVideo(videoId)))
            }
        }

        override val type: Int
            get() = mType

        override val mediaItems: List<MediaItem?>
            get() = mItems

        override val title: String?
            get() = "Row"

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

        override fun isEmpty(): Boolean = mItems.isEmpty()

        override val topic: Int
            get() = mTopic

        override val isChannelRow: Boolean
            get() = false

        override val isSearchTopicRow: Boolean
            get() = false

        override val rowKind: Int
            get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int
            get() = 0
    }

    private fun getVideo(group: VideoGroup, videoId: String?): Video {
        for (video in group.videos) {
            if (videoId == video.videoId) {
                return video
            }
        }

        throw AssertionError("No video $videoId")
    }

    private fun contains(group: VideoGroup, videoId: String?): Boolean {
        for (video in group.videos) {
            if (videoId == video.videoId) {
                return true
            }
        }

        return false
    }

    companion object {
        private const val MUSIC_ID = "music"
        private const val GAMING_ID = "gaming"
        private const val NO_CATEGORY_ID = "none"
        private const val UNKNOWN_ID = "unknown"
        private const val TECH_ID = "tech"
        private const val SPORTS_ID = "sports"
        private const val NEWS_ID = "news"
        private const val MUSIC_MIX_ID = "musicMix" // People & Blogs, YouTube's topics say music
        private const val GAME_VLOG_ID = "gameVlog" // People & Blogs, YouTube's topics say gaming
        private const val VLOG_ID = "vlog" // People & Blogs, other topics
        private const val PLAYER_VLOG_ID = "playerVlog" // People & Blogs, found by the player (no topics)
        private const val AI_ID = "ai" // Science & Technology with game footage: the gaming topic alone, no game genre
        private const val NO_TOPICS_ID = "noTopics" // Entertainment, YouTube found no topics

        // The bits of the category marks (see CategoryFilterData)
        private const val MUSIC = 0
        private const val GAMING = 1
        private const val SPORTS = 2
        private const val NEWS = 3
        private const val TECH = 4
    }
}
