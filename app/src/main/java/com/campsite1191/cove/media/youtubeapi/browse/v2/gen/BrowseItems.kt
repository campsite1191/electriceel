package com.campsite1191.cove.media.youtubeapi.browse.v2.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.*
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.ContinuationItem
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.ShelfRenderer

@Serializable
internal data class SectionWrapper(
    val itemSectionRenderer: ShelfListWrapper? = null,
    val richItemRenderer: RichItemRenderer? = null,
    val richSectionRenderer: RichSectionRenderer? = null,
    val continuationItemRenderer: ContinuationItemRenderer? = null,
    val gridVideoRenderer: VideoItem? = null, // Topic channel e.g. 'tanki - topic'
    val playlistVideoRenderer: VideoItem? = null, // ChannelPlaylist
    val gridPlaylistRenderer: PlaylistItem? = null, // ChannelPlaylist continuation
    val gridRenderer: GridRenderer? = null,
    val musicResponsiveHeaderRenderer: RadioItem? = null
)

@Serializable
internal data class TabRenderer(
    val title: String? = null,
    val content: Content? = null,
    val endpoint: NavigationEndpointItem? = null,
    val thumbnail: ThumbnailItem? = null,
    val presentationStyle: PresentationStyle? = null
) {
    @Serializable
    data class Content(
        val sectionListRenderer: SectionListRenderer? = null,
        val richGridRenderer: RichGridRenderer? = null,
        val tvSurfaceContentRenderer: TvSurfaceContentRenderer? = null
    )
    @Serializable
    data class PresentationStyle(
        val style: String? = null
    )
}

@Serializable
internal data class SectionListRenderer(
    val contents: List<SectionWrapper?>? = null
)

@Serializable
internal data class RichGridRenderer(
    val contents: List<SectionWrapper?>? = null,
    val header: Header? = null
) {
    @Serializable
    data class Header(
        val feedFilterChipBarRenderer: FeedFilterChipBarRenderer? = null,
        val chipBarViewModel: ChipBarViewModel? = null
    )
}

@Serializable
internal data class FeedFilterChipBarRenderer(
    val contents: List<ChipItemWrapper?>? = null
)

@Serializable
internal data class ChipBarViewModel(
    val chips: List<ChipItemWrapper?>? = null
)

@Serializable
internal data class ChipItemWrapper(
    val chipCloudChipRenderer: ChipCloudChipRenderer? = null,
    val chipViewModel: ChipViewModel? = null,
    val listItemViewModel: ListItemViewModel? = null
)

// WhatToWatch only
@Serializable
internal data class RichSectionRenderer(
    val content: Content? = null
) {
    @Serializable
    data class Content(
        val richShelfRenderer: RichShelfRenderer? = null
    ) {
        @Serializable
        data class RichShelfRenderer(
            val title: TextItem? = null,
            val contents: List<Content?>? = null
        ) {
            @Serializable
            data class Content(
                val richItemRenderer: RichItemRenderer? = null,
                val continuationItemRenderer: ContinuationItemRenderer? = null
            )
        }
    }
}

@Serializable
internal data class TvSurfaceContentRenderer(
    val content: Content? = null,
    val continuation: ContinuationItem? = null,
    val header: Header? = null // TV, a channel's page
) {
    @Serializable
    data class Content(
        val sectionListRenderer: ShelfListWrapper? = null,
        val gridRenderer: GridRenderer? = null, // TV
        val twoColumnRenderer: TwoColumnRenderer? = null // TV
    )
    @Serializable
    data class Header(
        val channelHeaderRenderer: ChannelHeaderRenderer? = null
    ) {
        @Serializable
        data class ChannelHeaderRenderer(
            val backgroundImage: ThumbnailItem? = null, // The art of the channel, whole (16:9): up to 2120x1192
            val buttons: List<Button?>? = null // Play mix, Subscribe, Join
        ) {
            @Serializable
            data class Button(
                val subscribeButtonRenderer: SubscribeButtonRenderer? = null
            )
        }
    }
}

@Serializable
internal data class TwoColumnRenderer(
    val leftColumn: LeftColumn? = null,
    val rightColumn: RightColumn? = null
) {
    @Serializable
    data class LeftColumn(
        val entityMetadataRenderer: EntityMetadataRenderer? = null
    ) {
        @Serializable
        data class EntityMetadataRenderer(
            val title: TextItem? = null
        )
    }
    @Serializable
    data class RightColumn(
        val playlistVideoListRenderer: PlaylistVideoListRenderer? = null
    )
}

@Serializable
internal data class TvSecondaryNavRenderer(
    val sections: List<Section?>? = null
) {
    @Serializable
    data class Section(
        val tvSecondaryNavSectionRenderer: TvSecondaryNavSectionRenderer? = null
    ) {
        @Serializable
        data class TvSecondaryNavSectionRenderer(
            val tabs: List<Tab> = emptyList()
        )
    }
}

// Subscriptions, Sports
@Serializable
internal data class ShelfListWrapper(
    val contents: List<Shelf?>? = null,
    val continuations: List<ContinuationItem?>? = null
)

// Common item (WhatToWatch, Subscriptions)
@Serializable
internal data class RichItemRenderer(
    val content: ItemWrapper? = null
)

// Common item (WhatToWatch, Subscriptions)
@Serializable
internal data class ContinuationItemRenderer(
    val continuationEndpoint: NavigationEndpoint? = null
)

@Serializable
internal data class ContinuationCommand(
    val token: String? = null
)

@Serializable
internal data class ChipCloudChipRenderer(
    val text: TextItem? = null,
    val content: Content? = null,
    val navigationEndpoint: NavigationEndpoint? = null // possible duplicate?
)

@Serializable
internal data class ChipViewModel(
    val text: String? = null,
    val displayType: String? = null,
    val tapCommand: OnTap? = null
)

@Serializable
internal data class ListItemViewModel(
    val title: TextItem? = null,
    val rendererContext: RendererContext? = null
)

@Serializable
internal data class NavigationEndpoint(
    val continuationCommand: ContinuationCommand? = null
)

/////

@Serializable
internal data class GuideItem(
    val thumbnail: ThumbnailItem? = null,
    val formattedTitle: TextItem? = null,
    val navigationEndpoint: NavigationEndpointItem? = null,
    val badges: Badges? = null,
    val presentationStyle: String? = null
) {
    @Serializable
    data class Badges(
        val liveBroadcasting: Boolean? = null
    )
}

// Kids only
@Serializable
internal data class AnchoredSectionRenderer(
    val title: String? = null,
    val navigationEndpoint: NavigationEndpointItem? = null,
    val content: ContentItem? = null
) {
    @Serializable
    data class ContentItem(
        val sectionListRenderer: SectionListRenderer? = null
    ) {
        @Serializable
        data class SectionListRenderer(
            val contents: List<ContentItem?>? = null
        ) {
            @Serializable
            data class ContentItem(
                val itemSectionRenderer: ItemSectionRenderer? = null
            ) {
                @Serializable
                data class ItemSectionRenderer(
                    val contents: List<ItemWrapper?>? = null
                )
            }
        }
    }
}

// Reel only. Basic data. No title or description.
@Serializable
internal data class ReelWatchEndpoint(
    val videoId: String? = null,
    val playerParams: String? = null,
    val params: String? = null,
    val thumbnail: ThumbnailItem? = null
)

// Reel only. Extended data.
@Serializable
internal data class ReelPlayerHeaderRenderer(
    val reelTitleText: TextItem? = null,
    val channelTitleText: TextItem? = null,
    val timestampText: TextItem? = null,
    val channelNavigationEndpoint: NavigationEndpointItem? = null,
    val channelThumbnail: ThumbnailItem? = null,
    val reelTitleOnClickCommand: NavigationEndpointItem? = null
)

// Corresponds to the row
@Serializable
internal data class Shelf(
    val shelfRenderer: ShelfRenderer? = null,
    val channelFeaturedContentRenderer: ChannelFeaturedContentRenderer? = null,
    val playlistVideoListRenderer: PlaylistVideoListRenderer? = null,
    val gridRenderer: GridRenderer? = null,
    val videoRenderer: VideoItem? = null,
    val playlistRenderer: PlaylistItem? = null
)

@Serializable
internal data class PlaylistVideoListRenderer(
    val contents: List<ItemWrapper?>? = null,
    val continuations: List<ContinuationItem?>? = null
)

@Serializable
internal data class GridRenderer(
    val items: List<ItemWrapper?>? = null,
    val continuations: List<ContinuationItem?>? = null,
    val showMoreText: TextItem? = null,
    val showFewerText: TextItem? = null
)

@Serializable
internal data class Content(
    val horizontalListRenderer: HorizontalListRenderer? = null,
    val sectionListRenderer: SectionListRenderer? = null
) {
    @Serializable
    data class HorizontalListRenderer(
        val items: List<ItemWrapper?>? = null,
        val continuations: List<ContinuationItem?>? = null
    )

    @Serializable
    data class SectionListRenderer(
        val contents: List<Shelf?>? = null
    ) {
        @Serializable
        data class Shelf(
            val shelfRenderer: ShelfRenderer? = null
        )
    }
}

@Serializable
internal data class ChannelFeaturedContentRenderer(
    val items: List<ItemWrapper?>? = null
)
