package com.campsite1191.cove.media.youtubeapi.common.models.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.ChipItemWrapper
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.ContinuationCommand
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.ContinuationItemRenderer
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.ReelWatchEndpoint
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.ContinuationItem
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.EngagementPanel
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.LikeButtonRenderer
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.Menu
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.VideoOwnerItem

@Serializable
internal data class NavigationEndpointItem(
    val clickTrackingParams: String? = null,
    val browseEndpoint: BrowseEndpoint? = null,
    val watchEndpoint: WatchEndpointItem? = null,
    val reelWatchEndpoint: ReelWatchEndpoint? = null,
    val watchPlaylistEndpoint: WatchEndpointItem? = null,
    val openPopupAction: PopupActionItem? = null,
    val showEngagementPanelEndpoint: ShowEngagementPanelEndpoint? = null,
    val searchEndpoint: SearchEndpoint? = null
) {
    @Serializable
    data class SearchEndpoint(
        val query: String? = null
    )
}

@Serializable
internal data class PopupActionItem(
    val popup: Popup? = null
) {
    @Serializable
    data class Popup(
        val overlaySectionRenderer: OverlaySectionRenderer? = null
    ) {
        @Serializable
        data class OverlaySectionRenderer(
            val overlay: Overlay? = null
        ) {
            @Serializable
            data class Overlay(
                val overlayTwoPanelRenderer: OverlayTwoPanelRenderer? = null
            ) {
                @Serializable
                data class OverlayTwoPanelRenderer(
                    val actionPanel: ActionPanel? = null
                ) {
                    @Serializable
                    data class ActionPanel(
                        val overlayPanelRenderer: OverlayPanelRenderer? = null
                    )
                }
            }
        }
    }
}

@Serializable
internal data class OverlayPanelRenderer(
    val content: Content? = null,
    val header: Header? = null
) {
    @Serializable
    data class Content(
        val overlayPanelItemListRenderer: OverlayPanelItemListRenderer? = null,
        val itemSectionRenderer: ItemSectionRenderer? = null
    ) {
        @Serializable
        data class OverlayPanelItemListRenderer(
            val items: List<Item?>? = null
        ) {
            @Serializable
            data class Item(
                val toggleButtonRenderer: ToggleButtonRenderer? = null,
                val subscribeButtonRenderer: SubscribeButtonRenderer? = null,
                val compactLinkRenderer: CompactLinkRenderer? = null
            )
        }

        @Serializable
        data class ItemSectionRenderer(
            val continuations: List<ContinuationItem?>? = null
        )
    }
    @Serializable
    data class Header(
        val overlayPanelHeaderRenderer: OverlayPanelHeaderRenderer? = null
    )
}

@Serializable
internal data class BrowseEndpoint(
    val browseId: String? = null,
    val params: String? = null,
    val canonicalBaseUrl: String? = null, // e.g. "/@handle"
    val pageAnimation: PageAnimation? = null
) {
    @Serializable
    data class PageAnimation(
        val preloadPageConfig: PreloadPageConfig? = null
    ) {
        @Serializable
        data class PreloadPageConfig(
            val ghostState: String? = null // the page shown while it loads, e.g. GHOST_STATE_EPISODIC_SHOW_PAGE
        )
    }
}

@Serializable
internal data class WatchEndpointItem(
    val videoId: String? = null,
    val playlistId: String? = null,
    val index: Int = 0,
    val params: String? = null,
    val startTimeSeconds: Int? = null
)

@Serializable
internal data class ChannelsEndpoint(
    val channelIds: List<String?>? = null,
    val params: String? = null
)

@Serializable
internal data class CommentEndpoint(
    val action: String? = null
)

@Serializable
internal data class DefaultServiceEndpoint(
    val authDeterminedCommand: AuthDeterminedCommand? = null
) {
    @Serializable
    data class AuthDeterminedCommand(
        val authenticatedCommand: ToggledServiceEndpoint? = null
    )
}

@Serializable
internal data class ToggledServiceEndpoint(
    val subscribeEndpoint: ChannelsEndpoint? = null,
    val unsubscribeEndpoint: ChannelsEndpoint? = null,
    val performCommentActionEndpoint: CommentEndpoint? = null
)

@Serializable
internal data class ShowEngagementPanelEndpoint(
    val engagementPanel: EngagementPanel? = null,
    val identifier: Identifier? = null,
    val globalConfiguration: GlobalConfiguration? = null
) {
    @Serializable
    data class Identifier(
        val tag: String? = null
    )
    @Serializable
    data class GlobalConfiguration(
        val params: String? = null
    )
}

@Serializable
internal data class ButtonContentWrapper(
    val videoOwnerRenderer: VideoOwnerItem? = null,
    val toggleButtonRenderer: ToggleButtonRenderer? = null,
    val buttonRenderer: ButtonRenderer? = null,
    val musicPlayButtonRenderer: MusicPlayButtonRenderer? = null,
    val likeButtonRenderer: LikeButtonRenderer? = null,
    val subscribeButtonRenderer: SubscribeButtonRenderer? = null
)

@Serializable
internal data class ButtonRenderer(
    val isDisabled: Boolean? = null,
    val text: TextItem? = null,
    val icon: IconItem? = null,
    val navigationEndpoint: NavigationEndpointItem? = null
)

@Serializable
internal data class ToggleButtonRenderer(
    val isToggled: Boolean? = null,
    val isDisabled: Boolean? = null,
    val defaultServiceEndpoint: ToggledServiceEndpoint? = null,
    val toggledServiceEndpoint: ToggledServiceEndpoint? = null
)

@Serializable
internal data class SubscribeButtonRenderer(
    val subscribed: Boolean? = null,
    val channelId: String? = null,
    val subscriberCountText: TextItem? = null,
    val shortSubscriberCountText: TextItem? = null,
    val longSubscriberCountText: TextItem? = null,
    val serviceEndpoints: List<DefaultServiceEndpoint?>? = null,
    val notificationPreferenceButton: NotificationPreferenceButton? = null,
    val onSubscribeEndpoints: List<ToggledServiceEndpoint?>? = null
)

@Serializable
internal data class CompactLinkRenderer(
    val serviceEndpoint: ServiceEndpoint? = null
)

@Serializable
internal data class MusicPlayButtonRenderer(
    val playNavigationEndpoint: NavigationEndpointItem? = null
)

@Serializable
internal data class TextItem(
    val runs: List<Run?>? = null,
    val simpleText: String? = null,
    val content: String? = null,
    val accessibility: AccessibilityItem? = null
) {
    @Serializable
    data class Run(
        val text: String? = null,
        val emoji: LiveChatEmoji? = null,
        val navigationEndpoint: NavigationEndpointItem? = null
    )

    override fun toString(): String {
        // Use empty string instead of super.toString() to fix output like "com.package.name.TextItem@0"
        return getText() ?: ""
    }
}

@Serializable
internal data class IconItem(
    val iconType: String? = null
)

@Serializable
internal data class LiveChatEmoji(
    val emojiId: String? = null,
    val image: ThumbnailItem? = null,
    val variantIds: List<String?>? = null,
    val shortcuts: List<String?>? = null,
    val isCustomEmoji: Boolean? = null
)

@Serializable
internal data class ThumbnailItem(
    val thumbnails: List<Thumbnail?>? = null,
    val sources: List<Thumbnail?>? = null
) {
    @Serializable
    data class Thumbnail(
        val url: String? = null,
        val width: String? = null,
        val height: String? = null
    )
}

@Serializable
internal data class AccessibilityItem(
    val accessibilityData: AccessibilityData? = null
) {
    @Serializable
    data class AccessibilityData(
        val label: String? = null
    )
}

@Serializable
internal data class ItemWrapper(
    val tileRenderer: TileItem? = null,
    val gridVideoRenderer: VideoItem? = null,
    val videoRenderer: VideoItem? = null,
    val pivotVideoRenderer: VideoItem? = null,
    val reelItemRenderer: VideoItem? = null,
    val compactVideoRenderer: VideoItem? = null,
    val tvMusicVideoRenderer: MusicItem? = null,
    val gridRadioRenderer: RadioItem? = null,
    val pivotRadioRenderer: RadioItem? = null,
    val compactRadioRenderer: RadioItem? = null,
    val gridChannelRenderer: ChannelItem? = null,
    val pivotChannelRenderer: ChannelItem? = null,
    val compactChannelRenderer: ChannelItem? = null,
    val gridPlaylistRenderer: PlaylistItem? = null,
    val pivotPlaylistRenderer: PlaylistItem? = null,
    val compactPlaylistRenderer: PlaylistItem? = null,
    val playlistRenderer: PlaylistItem? = null,
    val playlistVideoRenderer: VideoItem? = null, // ChannelPlaylist
    val musicTwoRowItemRenderer: RadioItem? = null, // YouTube Music
    val continuationItemRenderer: ContinuationItemRenderer? = null, // ChannelPlaylist
    val shortsLockupViewModel: ShortsItem? = null, // Shorts v2
    val lockupViewModel: LockupItem? = null, // Home video items v2
)

@Serializable
internal data class TileItem(
    val style: String? = null,
    val metadata: Metadata? = null,
    val header: Header? = null,
    val onSelectCommand: NavigationEndpointItem? = null,
    val menu: MenuWrapper? = null,
    val contentId: String? = null,
    val contentType: String? = null,
    val onLongPressCommand: OnLongPressCommand? = null
) {
    @Serializable
    data class Metadata(
        val tileMetadataRenderer: TileMetadataRenderer? = null
    )

    @Serializable
    data class Header(
        val tileHeaderRenderer: TileHeaderRenderer? = null,
        val richTextTileHeaderRenderer: RichTextTileHeaderRenderer? = null, // Video description (last row in the suggestions
        val trackTileHeaderRenderer: TrackTileHeaderRenderer? = null // Special case: music albums
        ) {
        @Serializable
        data class TileHeaderRenderer(
            val thumbnail: ThumbnailItem? = null,
            val thumbnailOverlays: List<ThumbnailOverlayItem?>? = null,
            val movingThumbnail: ThumbnailItem? = null, // v1
            val onFocusThumbnail: ThumbnailItem? = null // v2
        )

        /**
         * Video description (last row in the suggestions)
         */
        @Serializable
        data class RichTextTileHeaderRenderer(
            val textContent: List<TextItem?>? = null
        )

        @Serializable
        data class TrackTileHeaderRenderer(
            val title: TextItem? = null,
            val thumbnail: ThumbnailItem? = null,
            val duration: TextItem? = null
        )
    }

    @Serializable
    data class OnLongPressCommand(
        val showMenuCommand: ShowMenuCommand? = null,
        val showEngagementPanelEndpoint: ShowEngagementPanelEndpoint? = null
    )
}

@Serializable
internal data class ShowMenuCommand(
    val contentId: String? = null,
    val thumbnail: ThumbnailItem? = null,
    val title: TextItem? = null,
    val subtitle: TextItem? = null,
    val menu: MenuWrapper? = null
)

@Serializable
internal data class TileMetadataRenderer(
    val title: TextItem? = null,
    val lines: List<Line?>? = null
) {
    @Serializable
    data class Line(
        val lineRenderer: LineRenderer? = null
    ) {
        @Serializable
        data class LineRenderer(
            val items: List<Item?>? = null
        ) {
            @Serializable
            data class Item(
                val lineItemRenderer: LineItemRenderer? = null
            ) {
                @Serializable
                data class LineItemRenderer(
                    val text: TextItem? = null,
                    val badge: Badge? = null,
                    val icon: IconItem? = null // e.g. MY_VIDEOS: the icon of a tab of a channel's page
                ) {
                    @Serializable
                    data class Badge(
                        val metadataBadgeRenderer: MetadataBadgeRenderer? = null
                    ) {
                        @Serializable
                        data class MetadataBadgeRenderer(
                            val style: String? = null,
                            val label: String? = null
                        )
                    }
                }
            }
        }
    }
}

@Serializable
internal data class VideoItem(
    val thumbnail: ThumbnailItem? = null,
    val title: TextItem? = null,
    val headline: TextItem? = null,
    val shortBylineText: TextItem? = null,
    val longBylineText: TextItem? = null,
    val shortViewCountText: TextItem? = null,
    val viewCountText: TextItem? = null,
    val videoInfo: TextItem? = null,
    val publishedTimeText: TextItem? = null,
    val videoId: String? = null,
    val menu: MenuWrapper? = null,
    val badges: List<BadgeItem?>? = null,
    val upcomingEventData: UpcomingEvent? = null,
    val richThumbnail: RichThumbnailItem? = null,
    val thumbnailOverlays: List<ThumbnailOverlayItem?>? = null,
    val navigationEndpoint: NavigationEndpointItem? = null,
    val lengthText: TextItem? = null
) {
    @Serializable
    data class BadgeItem(
        val liveBadge: LiveBadge? = null,
        val upcomingEventBadge: UpcomingEventBadge? = null,
        val metadataBadgeRenderer: MetadataBadgeRenderer? = null
    ) {
        @Serializable
        data class LiveBadge(
            val label: TextItem? = null
        )

        @Serializable
        data class UpcomingEventBadge(
            val label: TextItem? = null
        )

        @Serializable
        data class MetadataBadgeRenderer(
            val label: String? = null,
            val style: String? = null
        )
    }

    @Serializable
    data class UpcomingEvent(
        val upcomingEventText: TextItem? = null,
        val startTime: String? = null
    )
}

@Serializable
internal data class MusicItem(
    val thumbnail: ThumbnailItem? = null,
    val primaryText: TextItem? = null,
    val secondaryText: TextItem? = null,
    val tertiaryText: TextItem? = null,
    val navigationEndpoint: NavigationEndpointItem? = null,
    val lengthText: TextItem? = null,
    val menu: MenuWrapper? = null
)

@Serializable
internal data class RadioItem(
    val thumbnail: ThumbnailItem? = null,
    val thumbnailRenderer: ThumbnailRenderer? = null,
    val title: TextItem? = null,
    val subtitle: TextItem? = null,
    val navigationEndpoint: NavigationEndpointItem? = null,
    val menu: MenuWrapper? = null
)

@Serializable
internal data class ChannelItem(
    val thumbnail: ThumbnailItem? = null,
    val title: TextItem? = null,
    val displayName: TextItem? = null,
    val channelId: String? = null,
    val videoCountText: TextItem? = null,
    val subscriberCountText: TextItem? = null
)

// Fully replace with VideoItem?
@Serializable
internal data class PlaylistItem(
    val thumbnail: ThumbnailItem? = null,
    val thumbnails: List<ThumbnailItem?>? = null,
    val thumbnailRenderer: ThumbnailRenderer? = null,
    val title: TextItem? = null,
    val videoCountText: TextItem? = null,
    val videoCountShortText: TextItem? = null,
    val playlistId: String? = null
)

@Serializable
internal data class ShortsItem(
    val accessibilityText: String? = null,
    val thumbnail: ThumbnailItem? = null,
    val onTap: OnTap? = null,
    val overlayMetadata: OverlayMetadata? = null
) {
    @Serializable
    data class OverlayMetadata(
        val primaryText: TextItem? = null,
        val secondaryText: TextItem? = null
    )
}

@Serializable
internal data class OnTap(
    val innertubeCommand: InnertubeCommand? = null
)

@Serializable
internal data class InnertubeCommand(
    val reelWatchEndpoint: ReelWatchEndpoint? = null,
    val watchEndpoint: WatchEndpointItem? = null,
    val showSheetCommand: ShowSheetCommand? = null,
    val feedbackEndpoint: FeedbackEndpoint? = null,
    val browseEndpoint: BrowseEndpoint? = null,
    val continuationCommand: ContinuationCommand? = null,
    val commandExecutorCommand: CommandExecutorCommand? = null,
    val showMenuCommand: ShowMenuCommand? = null,
    val openPopupAction: PopupActionItem? = null
)

@Serializable
internal data class ShowSheetCommand(
    val panelLoadingStrategy: PanelLoadingStrategy? = null
) {
    @Serializable
    data class PanelLoadingStrategy(
        val inlineContent: InlineContent? = null
    ) {
        @Serializable
        data class InlineContent(
            val sheetViewModel: SheetViewModel? = null
        ) {
            @Serializable
            data class SheetViewModel(
                val content: Content? = null
            ) {
                @Serializable
                data class Content(
                    val listViewModel: ListViewModel? = null
                )
            }
        }
    }
}

@Serializable
internal data class ListViewModel(
    val listItems: List<ChipItemWrapper?>? = null
)

@Serializable
internal data class CommandExecutorCommand(
    // WARN: don't merge ExecutorCommand with InnertubeCommand: Android 4 StackOverflowError
    // The node InnertubeCommand recursively reference itself
    val commands: List<Command?>? = null
) {
    @Serializable
    data class Command(
        val continuationCommand: ContinuationCommand? = null,
        val feedbackEndpoint: FeedbackEndpoint? = null
    )
}

@Serializable
internal data class LockupItem(
    val contentImage: ContentImage? = null, // thumbnail
    val metadata: MetadataItem? = null, // title, subtitle, channelId
    val rendererContext: RendererContext? = null, // videoId
    val contentId: String? = null,
    val contentType: String? = null // e.g. LOCKUP_CONTENT_TYPE_CHANNEL
) {
    @Serializable
    data class ContentImage(
        val thumbnailViewModel: ThumbnailViewModel? = null,
        val collectionThumbnailViewModel: CollectionThumbnailViewModel? = null
    ) {
        @Serializable
        data class ThumbnailViewModel(
            val image: ThumbnailItem? = null,
            val overlays: List<Overlay?>? = null
        ) {
            @Serializable
            data class Overlay(
                val thumbnailOverlayBadgeViewModel: ThumbnailOverlayBadgeViewModel? = null,
                val thumbnailBottomOverlayViewModel: ThumbnailBottomOverlayViewModel? = null
            ) {
                @Serializable
                data class ThumbnailOverlayBadgeViewModel(
                    val thumbnailBadges: List<ThumbnailBadge?>? = null
                )
                @Serializable
                data class ThumbnailBottomOverlayViewModel(
                    val progressBar: ProgressBar? = null,
                    val badges: List<ThumbnailBadge?>? = null
                ) {
                    @Serializable
                    data class ProgressBar(
                        val thumbnailOverlayProgressBarViewModel: ThumbnailOverlayProgressBarViewModel? = null
                    ) {
                        @Serializable
                        data class ThumbnailOverlayProgressBarViewModel(
                            val startPercent: Int? = null
                        )
                    }
                }
                @Serializable
                data class ThumbnailBadge(
                    val thumbnailBadgeViewModel: ThumbnailBadgeViewModel? = null
                ) {
                    @Serializable
                    data class ThumbnailBadgeViewModel(
                        val text: String? = null,
                        val badgeStyle: String? = null,
                        val icon: Icon? = null
                    ) {
                        @Serializable
                        data class Icon(
                            val sources: List<Source?>? = null
                        ) {
                            @Serializable
                            data class Source(
                                val clientResource: ClientResource? = null
                            ) {
                                @Serializable
                                data class ClientResource(
                                    val imageName: String? = null // e.g. MIX, PLAYLISTS, AUDIO, LIVE
                                )
                            }
                        }
                    }
                }
            }
        }
        @Serializable
        data class CollectionThumbnailViewModel(
            val primaryThumbnail: PrimaryThumbnail? = null
        ) {
            @Serializable
            data class PrimaryThumbnail(
                val thumbnailViewModel: ThumbnailViewModel? = null
            )
        }
    }
    @Serializable
    data class MetadataItem(
        val lockupMetadataViewModel: LockupMetadataViewModel? = null
    ) {
        @Serializable
        data class LockupMetadataViewModel(
            val title: TextItem? = null, // title
            val metadata: NestedMetadataItem? = null, // subtitle, channelId
            val menuButton: MenuButton? = null
        ) {
            @Serializable
            data class NestedMetadataItem(
                val contentMetadataViewModel: ContentMetadataViewModel? = null
            ) {
                @Serializable
                data class ContentMetadataViewModel(
                    val metadataRows: List<MetadataRow?>? = null
                ) {
                    @Serializable
                    data class MetadataRow(
                        val metadataParts: List<MetadataPart?>? = null,
                        val badges: List<Badge?>? = null // e.g. "Members only"
                    ) {
                        @Serializable
                        data class MetadataPart(
                            val text: TextItem? = null
                        )
                        @Serializable
                        data class Badge(
                            val badgeViewModel: BadgeViewModel? = null
                        ) {
                            @Serializable
                            data class BadgeViewModel(
                                val badgeText: String? = null,
                                val badgeStyle: String? = null // e.g. BADGE_MEMBERS_ONLY
                            )
                        }
                    }
                }
            }
            @Serializable
            data class MenuButton(
                val buttonViewModel: ButtonViewModel? = null
            ) {
                @Serializable
                data class ButtonViewModel(
                    val onTap: OnTap? = null
                )
            }
        }
    }
}

@Serializable
internal data class RendererContext(
    val commandContext: CommandContext? = null
) {
    @Serializable
    data class CommandContext(
        val onTap: OnTap? = null,
        val onLongPress: OnTap? = null
    )
}

@Serializable
internal data class ThumbnailRenderer(
    val playlistVideoThumbnailRenderer: ThumbnailRenderer? = null,
    val playlistCustomThumbnailRenderer: ThumbnailRenderer? = null,
    val musicThumbnailRenderer: ThumbnailRenderer? = null
) {
    @Serializable
    data class ThumbnailRenderer(
        val thumbnail: ThumbnailItem? = null
    )
}

@Serializable
internal data class MenuWrapper(
    val menuRenderer: MenuRenderer? = null
) {
    @Serializable
    data class MenuRenderer(
        val items: List<MenuItem?>? = null
    )
}

@Serializable
internal data class MenuItem(
    val menuServiceItemRenderer: MenuServiceItemRenderer? = null,
    val menuNavigationItemRenderer: MenuNavigationItemRenderer? = null
) {
    @Serializable
    data class MenuServiceItemRenderer(
        val text: TextItem? = null,
        val icon: IconItem? = null,
        val serviceEndpoint: ServiceEndpoint? = null,
        val command: NavigationEndpointItem? = null
    )
    @Serializable
    data class MenuNavigationItemRenderer(
        val navigationEndpoint: NavigationEndpointItem? = null
    )
}

@Serializable
internal data class ServiceEndpoint(
    val feedbackEndpoint: FeedbackEndpoint? = null,
    val recordNotificationInteractionsEndpoint: RecordNotificationInteractionsEndpoint? = null,
    val commandExecutorCommand: CommandExecutorCommand? = null
) {
    @Serializable
    data class RecordNotificationInteractionsEndpoint(
        val serializedInteractionsRequest: String? = null
    )
}

@Serializable
internal data class FeedbackEndpoint(
    val feedbackToken: String? = null
)

@Serializable
internal data class RichThumbnailItem(
    val movingThumbnailRenderer: MovingThumbnailRenderer? = null
) {
    @Serializable
    data class MovingThumbnailRenderer(
        val movingThumbnailDetails: ThumbnailItem? = null
    )
}

@Serializable
internal data class ThumbnailOverlayItem(
    val thumbnailOverlayTimeStatusRenderer: ThumbnailOverlayTimeStatusRenderer? = null,
    val thumbnailOverlayResumePlaybackRenderer: ThumbnailOverlayResumePlaybackRenderer? = null,
    val tileMetadataRenderer: TileMetadataRenderer? = null,
    val thumbnailOverlayStackingEffectRenderer: ThumbnailOverlayStackingEffectRenderer? = null, // a mix, a playlist, a show, a station
) {
    @Serializable
    data class ThumbnailOverlayTimeStatusRenderer(
        val text: TextItem? = null,
        val style: String? = null,
        val icon: IconItem? = null // e.g. PLAYLISTS
    )

    @Serializable
    data class ThumbnailOverlayResumePlaybackRenderer(
        val percentDurationWatched: Int? = null
    )

    /**
     * The thumbnails drawn behind the tile's own, as a stack: the tile is more than one video (see TileItem.isStation).
     * Only whether it's there is read. Its colors aren't fields here: a color YouTube changed from a number would fail the whole response.
     */
    @Serializable
    class ThumbnailOverlayStackingEffectRenderer
}

@Serializable
internal data class NotificationPreferenceButton(
    val subscriptionNotificationToggleButtonRenderer: SubscriptionNotificationToggleButtonRenderer? = null
) {
    @Serializable
    data class SubscriptionNotificationToggleButtonRenderer(
        val states: List<NotificationStateItem?>? = null,
        val currentStateId: Int? = null
    )
}

@Serializable
internal data class NotificationStateItem(
    val stateId: Int? = null,
    val nextStateId: Int? = null,
    val inlineMenuButton: InlineMenuButton? = null
) {
    @Serializable
    data class InlineMenuButton(
        val buttonRenderer: NotificationButtonRenderer? = null
    ) {
        @Serializable
        data class NotificationButtonRenderer(
            val text: TextItem? = null,
            val serviceEndpoint: NotificationServiceEndpoint? = null
        ) {
            @Serializable
            data class NotificationServiceEndpoint(
                val modifyChannelNotificationPreferenceEndpoint: ModifyChannelNotificationPreferenceEndpoint? = null
            ) {
                @Serializable
                data class ModifyChannelNotificationPreferenceEndpoint(
                    val params: String? = null
                )
            }
        }
    }
}

@Serializable
internal data class ResponseContext(
    val serviceTrackingParams: List<TrackingParam?>? = null,
    val globalConfigGroup: GlobalConfigGroup? = null
)

@Serializable
internal data class TrackingParam(
    val service: String? = null,
    val params: List<Param?>? = null
) {
    @Serializable
    data class Param(
        val key: String? = null,
        val value: String? = null
    )
}

@Serializable
internal data class GlobalConfigGroup(
    val rawColdConfigGroup: RawColdConfigGroup? = null,
    val coldHashData: String? = null,
    val hotHashData: String? = null
) {
    @Serializable
    data class RawColdConfigGroup(
        val configData: String? = null
    )
}

@Serializable
internal data class OverlayPanelHeaderRenderer(
    val title: TextItem? = null,
    val subtitle: TextItem? = null,
    val image: ThumbnailItem? = null
)

@Serializable
internal data class EngagementPanelTitleHeaderRenderer(
    val menu: Menu? = null,
    val title: TextItem? = null,
    /**
     * Beside the title, e.g. the number of comments of the comments panel ("212", "1.1K")
     */
    val contextualInfo: TextItem? = null
)
