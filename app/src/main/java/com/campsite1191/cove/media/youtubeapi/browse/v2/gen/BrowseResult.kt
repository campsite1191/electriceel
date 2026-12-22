package com.campsite1191.cove.media.youtubeapi.browse.v2.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.MenuWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.NavigationEndpointItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.PlaylistItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ResponseContext
import com.campsite1191.cove.media.youtubeapi.common.models.gen.SubscribeButtonRenderer
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.EngagementPanel

/**
 * Based on:
 *
 * browse_subs_chrome_12.02.2023.json
 */
@Serializable
internal data class BrowseResult(
    val contents: Contents? = null,
    val header: Header? = null,
    val onResponseReceivedActions: List<OnResponseReceivedAction?>? = null
) {
    @Serializable
    data class Contents(
        val twoColumnBrowseResultsRenderer: TwoColumnBrowseResultsRenderer? = null,
        val singleColumnBrowseResultsRenderer: TwoColumnBrowseResultsRenderer? = null
    ) {
        @Serializable
        data class TwoColumnBrowseResultsRenderer(
            val tabs: List<Tab?>? = null
        )
    }
    @Serializable
    data class Header(
        val playlistHeaderRenderer: PlaylistItem? = null,
        val musicHeaderRenderer: PlaylistItem? = null
    )
}

@Serializable
internal data class Tab(
    val tabRenderer: TabRenderer? = null,
    val expandableTabRenderer: TabRenderer? = null
)

@Serializable
internal data class ContinuationResult(
    val onResponseReceivedActions: List<OnResponseReceivedAction?>? = null
)

@Serializable
internal data class OnResponseReceivedAction(
    val appendContinuationItemsAction: AppendContinuationItemsAction? = null,
    val reloadContinuationItemsCommand: ReloadContinuationItemsCommand? = null,
    val navigateAction: NavigateAction? = null
) {
    @Serializable
    data class AppendContinuationItemsAction(
        val continuationItems: List<SectionWrapper?>? = null
    )

    @Serializable
    data class ReloadContinuationItemsCommand(
        val continuationItems: List<SectionWrapper?>? = null,
        val slot: String? = null
    )

    @Serializable
    data class NavigateAction(
        val endpoint: NavigationEndpointItem? = null
    )
}

@Serializable
internal data class GuideResult(
    val items: List<Item?>? = null,
    val responseContext: ResponseContext? = null
) {
    @Serializable
    data class Item(
        val guideSubscriptionsSectionRenderer: GuideSectionRenderer? = null,
        val guideSectionRenderer: GuideSectionRenderer? = null
    ) {
        @Serializable
        data class GuideSectionRenderer(
            val items: List<GuideItemWrapper?>? = null
        ) {
            @Serializable
            data class GuideItemWrapper(
                val guideEntryRenderer: GuideItem? = null,
                val guideCollapsibleEntryRenderer: GuideCollapsibleEntryRenderer? = null
            ) {
                @Serializable
                data class GuideCollapsibleEntryRenderer(
                    val expandableItems: List<ExpandableItem?>? = null
                ) {
                    @Serializable
                    data class ExpandableItem(
                        val guideEntryRenderer: GuideItem? = null
                    )
                }
            }
        }
    }
}

@Serializable
internal data class BrowseResultKids(
    val contents: Contents? = null
) {
    @Serializable
    data class Contents(
        val kidsHomeScreenRenderer: KidsHomeScreenRenderer? = null
    ) {
        @Serializable
        data class KidsHomeScreenRenderer(
            val anchors: List<Anchor?>? = null
        ) {
            @Serializable
            data class Anchor(
                val anchoredSectionRenderer: AnchoredSectionRenderer? = null
            )
        }
    }
}

@Serializable
internal data class ReelResult(
    val replacementEndpoint: ReplacementEndpoint? = null,
    val overlay: Overlay? = null,
    val sequenceContinuation: String? = null, // first continuation
    val continuationEndpoint: NavigationEndpoint? = null, // subsequent continuations
    val engagementPanels: List<EngagementPanel?>? = null
) {
    @Serializable
    data class ReplacementEndpoint(
        val reelWatchEndpoint: ReelWatchEndpoint? = null
    )
    @Serializable
    data class Overlay(
        val reelPlayerOverlayRenderer: ReelPlayerOverlayRenderer? = null
    ) {
        @Serializable
        data class ReelPlayerOverlayRenderer(
            val reelPlayerHeaderSupportedRenderers: ReelPlayerHeaderSupportedRenderers? = null,
            val menu: MenuWrapper? = null
        ) {
            @Serializable
            data class ReelPlayerHeaderSupportedRenderers(
                val reelPlayerHeaderRenderer: ReelPlayerHeaderRenderer? = null
            )
        }
    }
}

@Serializable
internal data class ReelContinuationResult(
    val entries: List<EntryItem?>? = null,
    val continuationEndpoint: NavigationEndpoint? = null,
    val continuation: String? = null
) {
    @Serializable
    data class EntryItem(
        val command: Command? = null
    ) {
        @Serializable
        data class Command(
            val reelWatchEndpoint: ReelWatchEndpoint? = null
        )
    }
}

/**
 * Only the bell of a channel page of the TV client, the rest of the page is skipped
 */
@Serializable
internal data class ChannelBellResultTV(
    val contents: Contents? = null
) {
    @Serializable
    data class Contents(
        val tvBrowseRenderer: TvBrowseRenderer? = null
    ) {
        @Serializable
        data class TvBrowseRenderer(
            val content: Content? = null
        ) {
            @Serializable
            data class Content(
                val tvSurfaceContentRenderer: TvSurfaceContentRenderer? = null
            ) {
                @Serializable
                data class TvSurfaceContentRenderer(
                    val header: Header? = null
                ) {
                    @Serializable
                    data class Header(
                        val channelHeaderRenderer: ChannelHeaderRenderer? = null
                    ) {
                        @Serializable
                        data class ChannelHeaderRenderer(
                            val buttons: List<Button?>? = null
                        ) {
                            @Serializable
                            data class Button(
                                val subscribeButtonRenderer: SubscribeButtonRenderer? = null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Serializable
internal data class BrowseResultTV(
    val contents: Contents? = null
) {
    @Serializable
    data class Contents(
        val tvBrowseRenderer: TvBrowseRenderer? = null
    ) {
        @Serializable
        data class TvBrowseRenderer(
            val content: Content? = null
        ) {
            @Serializable
            data class Content(
                val tvSurfaceContentRenderer: TvSurfaceContentRenderer? = null,
                val tvSecondaryNavRenderer: TvSecondaryNavRenderer? = null
            )
        }
    }
}
