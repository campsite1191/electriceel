package com.campsite1191.cove.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeOrderResolverTest {
    @Test
    fun recognizedEpisodeMarkersSortBySeasonAndEpisode() {
        val order = EpisodeOrderResolver.resolve(
            "The Show",
            listOf(
                episode("The Show S02E03 - Three"),
                episode("The Show 2x01 - One"),
                episode("The Show Season 1 Episode 2 - Two"),
                episode("The Show Episode 3 - Three")
            )
        )

        assertEquals(listOf(2, 3, 1, 0), order)
    }

    @Test
    fun jumbledSeasonsAndDuplicateNumbersKeepStableTies() {
        val order = EpisodeOrderResolver.resolve(
            "The Show",
            listOf(
                episode("The Show S02E02"),
                episode("The Show S01E03"),
                episode("The Show S02E01"),
                episode("The Show S01E03 - Alternate cut")
            )
        )

        assertEquals(listOf(1, 3, 2, 0), order)
    }

    @Test
    fun smallUnnumberedSpecialsStayAfterEpisodesInOriginalOrder() {
        val order = EpisodeOrderResolver.resolve(
            "The Show",
            listOf(
                episode("The Show S01E04"),
                episode("The Show Christmas special"),
                episode("The Show S01E01"),
                episode("The Show S01E02"),
                episode("The Show S01E03")
            )
        )

        assertEquals(listOf(2, 3, 4, 0, 1), order)
    }

    @Test
    fun tooManyUnnumberedItemsFallBack() {
        val order = EpisodeOrderResolver.resolve(
            "The Show",
            listOf(
                episode("The Show S01E01"),
                episode("The Show S01E02"),
                episode("The Show bonus"),
                episode("The Show interview")
            )
        )

        assertNull(order)
    }

    @Test
    fun fewerThanThreePlayableItemsFallBack() {
        val order = EpisodeOrderResolver.resolve(
            "The Show",
            listOf(episode("The Show S01E01"), episode("The Show S01E02"), episode("The Show S01E03", false))
        )

        assertNull(order)
    }

    @Test
    fun unplayableItemsDoNotCountTowardSeriesConfidence() {
        val order = EpisodeOrderResolver.resolve(
            "The Show",
            listOf(
                episode("The Show S01E03"),
                episode("The Show S01E01"),
                episode("The Show S01E02"),
                episode("Unavailable", false)
            )
        )

        assertEquals(listOf(1, 2, 0), order)
    }

    @Test
    fun conflictingOrMissingSeriesStemsFallBack() {
        val episodes = listOf(episode("The Show S01E01"), episode("Another Show S01E02"), episode("The Show S01E03"))

        assertNull(EpisodeOrderResolver.resolve("The Show", episodes))
        assertNull(EpisodeOrderResolver.resolve(null, episodes))
    }

    @Test
    fun candidateOrdersMustAgreeOnTheNextVideo() {
        assertEquals("next", EpisodeOrderResolver.agreeingNextVideoId("current", listOf(listOf("current", "next"), listOf("current", "next", "later"))))
        assertNull(EpisodeOrderResolver.agreeingNextVideoId("current", listOf(listOf("current", "next"), listOf("current", "different"))))
        assertNull(EpisodeOrderResolver.agreeingNextVideoId("current", listOf(listOf("current"), listOf("current", "next"))))
        assertNull(EpisodeOrderResolver.agreeingNextVideoId("current", listOf(listOf("other", "next"))))
    }

    private fun episode(title: String, isPlayable: Boolean = true) = EpisodeOrderResolver.Episode(title, isPlayable)
}
