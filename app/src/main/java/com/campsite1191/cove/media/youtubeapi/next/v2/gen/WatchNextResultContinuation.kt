package com.campsite1191.cove.media.youtubeapi.next.v2.gen

import kotlinx.serialization.Serializable

@Serializable
internal data class WatchNextResultContinuation(
    val continuationContents: ContinuationContents? = null,
    val contents: Contents? = null
) {
    @Serializable
    data class ContinuationContents(
        val horizontalListContinuation: GridContinuationWrapper? = null,
        val gridContinuation: GridContinuationWrapper? = null, // TV?
        val playlistVideoListContinuation: GridContinuationWrapper? = null, // TV
        val tvSurfaceContentContinuation: TvSurfaceContentContinuation? = null, // TV
        val sectionListContinuation: SectionListContinuation? = null, // Home continuation TV
    )

    @Serializable
    data class Contents(
        val singleColumnWatchNextResults: SingleColumnWatchNextResults? = null
    ) {
        @Serializable
        data class SingleColumnWatchNextResults(
            val results: Results? = null
        ) {
            @Serializable
            data class Results(
                val results: Results? = null
            ) {
                @Serializable
                data class Results(
                    val trackingParams: String? = null
                )
            }
        }
    }
}