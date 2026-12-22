package com.campsite1191.cove.media.youtubeapi.next.v2.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.ChipItemWrapper
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.GridRenderer
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.SectionWrapper
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.Shelf
import com.campsite1191.cove.media.youtubeapi.common.models.gen.*

@Serializable
internal data class NextVideoItem(
    val item: Item? = null,
    val endpoint: Endpoint? = null
) {
    @Serializable
    data class Item(val previewButtonRenderer: PreviewButtonRenderer? = null) {
        @Serializable
        data class PreviewButtonRenderer(val thumbnail: ThumbnailItem? = null, val title: TextItem? = null, val byline: TextItem? = null)
    }

    @Serializable
    data class Endpoint(val watchEndpoint: WatchEndpointItem? = null)
}

@Serializable
internal data class ShelfRenderer(
    val title: TextItem? = null,
    val content: Content? = null,
    val headerRenderer: HeaderRenderer? = null,
    val endpoint: NavigationEndpointItem? = null,
    val tvhtml5ShelfRendererType: String? = null,
    val icon: IconItem? = null
) {
    @Serializable
    data class Content(
        val gridRenderer: GridRenderer? = null,
        val expandedShelfContentsRenderer: ExpandedShelfContentsRenderer? = null,
        val horizontalListRenderer: HorizontalListRenderer? = null
    ) {
        @Serializable
        data class ExpandedShelfContentsRenderer(
            val items: List<ItemWrapper?>? = null
        )

        @Serializable
        data class HorizontalListRenderer(
            val items: List<ItemWrapper?>? = null,
            val continuations: List<ContinuationItem?>? = null
        )
    }

    @Serializable
    data class HeaderRenderer(
        val shelfHeaderRenderer: ShelfHeaderRenderer? = null,
        val chipCloudRenderer: ChipCloudRenderer? = null
    ) {
        @Serializable
        data class ShelfHeaderRenderer(
                val title: TextItem? = null,
                val avatarLockup: AvatarLockup? = null,
                val buttons: List<ButtonContentWrapper?>? = null
        ) {
            @Serializable
            data class AvatarLockup(
                val avatarLockupRenderer: AvatarLockupRenderer? = null
            ) {
                @Serializable
                data class AvatarLockupRenderer(
                    val title: TextItem? = null
                )
            }
        }

        @Serializable
        data class ChipCloudRenderer(
             val chips: List<ChipItemWrapper?>? = null
        )
    }
}

@Serializable
internal data class GridContinuationWrapper(
    val items: List<ItemWrapper?>? = null,
    val contents: List<ItemWrapper?>? = null, // TV
    val continuations: List<ContinuationItem?>? = null
)

@Serializable
internal data class TvSurfaceContentContinuation(
    val content: Content? = null
) {
    @Serializable
    data class Content(
        val gridRenderer: GridContinuationWrapper? = null,
        val sectionListRenderer: SectionListContinuation? = null
    )
}

@Serializable
internal data class SectionListContinuation(
    val contents: List<Shelf?>? = null,
    val continuations: List<ContinuationItem?>? = null
)

@Serializable
internal data class ContinuationItem(
    val reloadContinuationData: ReloadContinuationData? = null,
    val nextContinuationData: NextContinuationData? = null,
    val nextRadioContinuationData: NextContinuationData? = null,
    val invalidationContinuationData: LiveChatContinuationData? = null, // live chats
    val timedContinuationData: LiveChatContinuationData? = null // live chats
) {
    @Serializable
    data class ReloadContinuationData(
            val continuation: String? = null
    )

    @Serializable
    data class NextContinuationData(
            val continuation: String? = null,
            val label: TextItem? = null
    )

    @Serializable
    data class LiveChatContinuationData(
            val timeoutMs: Int? = null,
            val continuation: String? = null
    )
}

@Serializable
internal data class VideoOwnerItem(
    val thumbnail: ThumbnailItem? = null,
    val title: TextItem? = null,
    val subscribed: Boolean? = null,
    val subscriberCountText: TextItem? = null,
    val subscriptionButton: SubscriptionButton? = null,
    val subscribeButton: SubscribeButton? = null,
    val navigationEndpoint: NavigationEndpointItem? = null,
    val badges: List<VideoMetadataRenderer.Badge?>? = null
) {
    @Serializable
    data class SubscriptionButton(
            val subscribed: Boolean? = null
    )

    @Serializable
    data class SubscribeButton(
            val subscribeButtonRenderer: SubscribeButtonRenderer? = null
    )
}

@Serializable
internal data class VideoMetadataRenderer(
    val owner: Owner? = null,
    val title: TextItem? = null,
    val byline: TextItem? = null,
    val albumName: TextItem? = null,
    val videoId: String? = null,
    val description: TextItem? = null,
    val publishedTimeText: TextItem? = null,
    val publishedTime: TextItem? = null,
    val dateText: TextItem? = null,
    val viewCountText: TextItem? = null,
    val shortViewCountText: TextItem? = null,
    val viewCount: ViewCount? = null,
    val likeStatus: String? = null,
    val likeButton: LikeButton? = null,
    val badges: List<Badge?>? = null,
    val thumbnailOverlays: List<ThumbnailOverlayItem?>? = null
) {
    @Serializable
    data class Owner(
            val videoOwnerRenderer: VideoOwnerItem? = null
    )

    @Serializable
    data class ViewCount(
            val videoViewCountRenderer: VideoViewCountRenderer? = null
    ) {
        @Serializable
        data class VideoViewCountRenderer(
                val viewCount: TextItem? = null,
                val shortViewCount: TextItem? = null,
                val isLive: Boolean? = null
        )
    }

    @Serializable
    data class LikeButton(
            val likeButtonRenderer: LikeButtonRenderer? = null
    )

    @Serializable
    data class Badge(
            val upcomingEventBadge: UpcomingEventBadge? = null,
            val metadataBadgeRenderer: MetadataBadgeRenderer? = null // e.g. "Members only"
    ) {
        @Serializable
        data class UpcomingEventBadge(
                val label: TextItem? = null
        )

        @Serializable
        data class MetadataBadgeRenderer(
                val label: String? = null,
                val style: String? = null,
                val icon: BadgeIcon? = null
        )

        @Serializable
        data class BadgeIcon(
                val iconType: String? = null
        )
    }
}

@Serializable
internal data class LikeButtonRenderer(
    val likeStatus: String? = null,
    val likeCount: Int? = null,
    val likeCountText: TextItem? = null
)

@Serializable
internal data class ButtonStateItem(
    val subscribeButton: SubscribeButton? = null,
    val likeButton: LikeButton? = null,
    val dislikeButton: DislikeButton? = null,
    val channelButton: ChannelButton? = null,
    val buttons: List<GenericButton?>? = null
) {
    @Serializable
    data class SubscribeButton(
            val toggleButtonRenderer: ToggleButtonRenderer? = null
    )

    @Serializable
    data class LikeButton(
            val toggleButtonRenderer: ToggleButtonRenderer? = null
    )

    @Serializable
    data class DislikeButton(
            val toggleButtonRenderer: ToggleButtonRenderer? = null
    )

    @Serializable
    data class ChannelButton(
            val videoOwnerRenderer: VideoOwnerItem? = null
    )

    @Serializable
    data class GenericButton(
            val type: String? = null,
            val button: ButtonContentWrapper? = null
    )
}

@Serializable
internal data class PlaylistInfo(
    val title: String? = null,
    val currentIndex: Int? = null,
    val playlistId: String? = null,
    val totalVideos: Int? = null,
    val ownerName: TextItem? = null,
    val isEditable: Boolean? = null
)

//////////

@Serializable
internal data class EngagementPanel(
    val engagementPanelSectionListRenderer: EngagementPanelSectionListRenderer? = null
) {
    @Serializable
    data class EngagementPanelSectionListRenderer(
        val panelIdentifier: String? = null,
        val header: Header? = null,
        val content: Content? = null,
        val identifier: Identifier? = null
    ) {
        @Serializable
        data class Header(
            val engagementPanelTitleHeaderRenderer: EngagementPanelTitleHeaderRenderer? = null,
            val overlayPanelHeaderRenderer: OverlayPanelHeaderRenderer? = null
        )
        @Serializable
        data class Content(
            val structuredDescriptionContentRenderer: StructuredDescriptionContentRenderer? = null,
            val macroMarkersListRenderer: MacroMarkersListRenderer? = null,
            val sectionListRenderer: SectionListRenderer? = null,
            val listViewModel: ListViewModel? = null,
            val itemSectionRenderer: ItemSectionRenderer? = null
        ) {
            /**
             * The buttons of a collaborator's panel: its subscribe button, then "Go to channel"
             */
            @Serializable
            data class ItemSectionRenderer(
                val contents: List<Item?>? = null
            ) {
                @Serializable
                data class Item(
                    val subscribeButtonRenderer: SubscribeButtonRenderer? = null
                )
            }
            @Serializable
            data class StructuredDescriptionContentRenderer(
                 val items: List<Item?>? = null
            ) {
                @Serializable
                data class Item(
                    val videoDescriptionHeaderRenderer: VideoDescriptionHeaderRenderer? = null,
                    val expandableVideoDescriptionBodyRenderer: ExpandableVideoDescriptionBodyRenderer? = null
                )
            }
            @Serializable
            data class MacroMarkersListRenderer(
                val contents: List<ChapterItemWrapper?> = emptyList()
            )
            @Serializable
            data class SectionListRenderer(
                val contents: List<SectionWrapper?>? = null
            )
        }
        @Serializable
        data class Identifier(
            val tag: String? = null
        )
    }
}

@Serializable
internal data class VideoDescriptionHeaderRenderer(
    val title: TextItem? = null,
    val channel: TextItem? = null,
    val views: TextItem? = null,
    val publishDate: TextItem = TextItem(),
    val channelNavigationEndpoint: NavigationEndpointItem? = null,
    val factoid: List<Factoid?>? = null
)

@Serializable
internal data class ExpandableVideoDescriptionBodyRenderer(
    val descriptionBodyText: TextItem? = null,
    val label: TextItem? = null
)

@Serializable
internal data class Factoid(
    val factoidRenderer: FactoidRenderer? = null
) {
    @Serializable
    data class FactoidRenderer(
        val value: TextItem? = null,
        val label: TextItem? = null,
        val accessibilityText: String? = null
    )
}

@Serializable
internal data class Menu(
    val sortFilterSubMenuRenderer: SortFilterSubMenuRenderer? = null
) {
    @Serializable
    data class SortFilterSubMenuRenderer(
        val subMenuItems: List<SubMenuItem> = emptyList()
    )
}

@Serializable
internal data class SubMenuItem(
    val continuation: ContinuationItem? = null
)

///////// Chapters V1

@Serializable
internal data class ChapterItem(
    val chapterRenderer: ChapterRenderer? = null
)

@Serializable
internal data class ChapterRenderer(
    val title: TextItem? = null,
    val timeRangeStartMillis: Long? = null,
    val thumbnail: ThumbnailItem? = null
)

///////// Chapters V2

@Serializable
internal data class ChapterItemWrapper(
    val chapterRenderer: ChapterRenderer? = null,
    val macroMarkersListItemRenderer: MacroMarkersListItemRenderer? = null,

    // Chapters V3
    val title: TextItem? = null,
    val startMillis: String? = null,
    val durationMillis: String? = null,
    val thumbnailDetails: ThumbnailItem? = null
)

@Serializable
internal data class MacroMarkersListItemRenderer(
    val title: TextItem? = null,
    val timeDescription: TextItem? = null,
    val thumbnail: ThumbnailItem? = null,
    val onTap: TapItem? = null
)

@Serializable
internal data class TapItem(
    val watchEndpoint: WatchEndpointItem? = null
)

///////// Chapters V3

@Serializable
internal data class Marker(
    val title: TextItem? = null,
    val startMillis: String? = null,
    val durationMillis: String? = null,
    val thumbnailDetails: ThumbnailItem? = null
)

//////////

@Serializable
internal data class NextVideoRenderer(
    val maybeHistoryEndpointRenderer: NextVideoItem? = null,
    val autoplayEndpointRenderer: NextVideoItem? = null,
    val autoplayVideoWrapperRenderer: AutoplayVideoWrapperRenderer? = null
) {
    @Serializable
    data class AutoplayVideoWrapperRenderer(
        val primaryEndpointRenderer: PrimaryEndpointRenderer? = null
    ) {
        @Serializable
        data class PrimaryEndpointRenderer(
            val autoplayEndpointRenderer: NextVideoItem? = null
        )
    }
}
