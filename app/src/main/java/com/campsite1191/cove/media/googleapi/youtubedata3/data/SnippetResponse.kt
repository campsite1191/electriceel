package com.campsite1191.cove.media.googleapi.youtubedata3.data

import kotlinx.serialization.Serializable

@Serializable
internal data class SnippetResponse(
    val items: List<SnippetWrapper?>? = null
)

@Serializable
internal data class SnippetWrapper(
    val kind: String? = null,
    val id: String? = null,
    val snippet: Snippet? = null,
    val contentDetails: ContentDetails? = null,
    val topicDetails: TopicDetails? = null,
    val statistics: Statistics? = null
) {
    @Serializable
    data class Snippet(
        val title: String? = null,
        val description: String? = null,
        val channelId: String? = null,
        val customUrl: String? = null, // canonical channelId
        val channelTitle: String? = null,
        val publishedAt: String? = null,
        val categoryId: String? = null, // type of the content?
        val thumbnails: ThumbnailsHolder? = null,
        val localized: Localized? = null
    ) {
        @Serializable
        data class ThumbnailsHolder(
            val default: ThumbnailItem? = null,
            val medium: ThumbnailItem? = null,
            val high: ThumbnailItem? = null,
            val standard: ThumbnailItem? = null,
            val maxres: ThumbnailItem? = null,
        ) {
            @Serializable
            data class ThumbnailItem(
                val url: String? = null,
                val width: Int? = null,
                val height: Int? = null
            )
        }

        @Serializable
        data class Localized(
            val title: String? = null,
            val description: String? = null
        )
    }

    @Serializable
    data class TopicDetails(
        val topicCategories: List<String?>? = null // e.g. https://en.wikipedia.org/wiki/Music
    )

    @Serializable
    data class ContentDetails(
        val duration: String? = null, // PT2H4M4S
        val itemCount: Int? = null // for playlists
    )

    @Serializable
    data class Statistics(
        val viewCount: String? = null // a number in a string, e.g. "1234567"
    )
}
