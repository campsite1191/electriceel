package com.campsite1191.cove.manager

import java.util.Locale

internal object EpisodeOrderResolver {
    data class Episode(val title: String?, val isPlayable: Boolean)

    private data class NumberedEpisode(val index: Int, val season: Int, val number: Int, val seriesStem: String)

    private val episodeMarkers = listOf(
        Regex("""\bS(\d{1,3})\s*E(\d{1,4})\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(\d{1,3})\s*[x×]\s*(\d{1,4})\b""", RegexOption.IGNORE_CASE),
        Regex("""\bSeason\s+(\d{1,3})\s*[, :-]?\s*Episode\s+(\d{1,4})\b""", RegexOption.IGNORE_CASE),
        Regex("""\bEpisode\s+(\d{1,4})\b""", RegexOption.IGNORE_CASE)
    )
    private val seasonLabel = Regex("""\bseason\s*\d{1,3}\b|\bs\d{1,3}\b""", RegexOption.IGNORE_CASE)
    private val playlistSuffix = Regex("""\b(?:complete|full|all)\s+(?:series|seasons?|episodes?)\b|\bepisodes?\b""", RegexOption.IGNORE_CASE)
    private val nonWord = Regex("""[^\p{L}\p{N}]+""")
    private val stopWords = setOf("a", "an", "and", "the")

    fun resolve(playlistTitle: String?, episodes: List<Episode>): List<Int>? {
        val playableIndices = episodes.indices.filter { episodes[it].isPlayable }
        if (playableIndices.size < MIN_PLAYABLE_EPISODES) {
            return null
        }

        val numbered = playableIndices.mapNotNull { index -> parseEpisode(index, episodes[index].title) }
        val unnumberedCount = playableIndices.size - numbered.size
        if (numbered.size < MIN_PLAYABLE_EPISODES || numbered.size * 100 < playableIndices.size * MIN_NUMBERED_PERCENT) {
            return null
        }
        if (unnumberedCount * 100 > playableIndices.size * MAX_UNNUMBERED_PERCENT) {
            return null
        }
        if (!matchesSeries(playlistTitle, numbered)) {
            return null
        }

        return numbered.sortedWith(compareBy<NumberedEpisode> { it.season }.thenBy { it.number }.thenBy { it.index })
            .map { it.index } + playableIndices.filter { index -> numbered.none { it.index == index } }
    }

    fun agreeingNextVideoId(currentVideoId: String, candidateOrders: List<List<String>>): String? {
        val matchingOrders = candidateOrders.filter { currentVideoId in it }
        if (matchingOrders.isEmpty()) {
            return null
        }

        val nextVideoIds = matchingOrders.map { order -> order.getOrNull(order.indexOf(currentVideoId) + 1) }.distinct()
        return nextVideoIds.singleOrNull()
    }

    private fun parseEpisode(index: Int, title: String?): NumberedEpisode? {
        if (title.isNullOrBlank()) {
            return null
        }

        for ((markerIndex, marker) in episodeMarkers.withIndex()) {
            val match = marker.find(title) ?: continue
            val season = if (markerIndex == EPISODE_ONLY_MARKER_INDEX) 1 else match.groupValues[1].toIntOrNull() ?: continue
            val numberGroup = if (markerIndex == EPISODE_ONLY_MARKER_INDEX) 1 else 2
            val number = match.groupValues[numberGroup].toIntOrNull() ?: continue

            return NumberedEpisode(index, season, number, normalizeStem(title.substring(0, match.range.first)))
        }

        return null
    }

    private fun matchesSeries(playlistTitle: String?, numbered: List<NumberedEpisode>): Boolean {
        val playlistStem = normalizeStem(playlistTitle.orEmpty())
        val episodeStems = numbered.map { it.seriesStem }
        if (playlistStem.isEmpty() || episodeStems.any(String::isEmpty)) {
            return false
        }

        val firstStem = episodeStems.first()
        return episodeStems.all { isSameSeries(firstStem, it) && isSameSeries(playlistStem, it) }
    }

    private fun normalizeStem(value: String): String = value.lowercase(Locale.ROOT)
        .replace(seasonLabel, " ")
        .replace(playlistSuffix, " ")
        .replace(nonWord, " ")
        .trim()
        .split(WHITESPACE)
        .filter { it.isNotEmpty() && it !in stopWords }
        .joinToString(" ")

    private fun isSameSeries(first: String, second: String): Boolean {
        val firstWords = first.split(WHITESPACE)
        val secondWords = second.split(WHITESPACE)
        val shorter = if (firstWords.size <= secondWords.size) firstWords else secondWords
        val longer = if (firstWords.size <= secondWords.size) secondWords else firstWords

        if (shorter.isEmpty() || shorter.any { it !in longer }) {
            return false
        }

        if (shorter.size == 1) {
            return shorter.single().length >= MIN_SINGLE_WORD_LENGTH && longer.first() == shorter.single()
        }

        return true
    }

    private const val MIN_PLAYABLE_EPISODES = 3
    private const val MIN_NUMBERED_PERCENT = 80
    private const val MAX_UNNUMBERED_PERCENT = 20
    private const val MIN_SINGLE_WORD_LENGTH = 4
    private const val EPISODE_ONLY_MARKER_INDEX = 3
    private val WHITESPACE = Regex("\\s+")
}
