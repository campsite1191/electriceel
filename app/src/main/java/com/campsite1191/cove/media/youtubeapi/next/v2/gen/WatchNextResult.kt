package com.campsite1191.cove.media.youtubeapi.next.v2.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.ItemWrapper

@Serializable
internal data class WatchNextResult(
    val contents: Contents? = null,
    val transportControls: TransportControls? = null,
    val playerOverlays: PlayerOverlays? = null,
    val engagementPanels: List<EngagementPanel?>? = null,
    val frameworkUpdates: FrameworkUpdates? = null
) {
    @Serializable
    data class Contents(
        val singleColumnWatchNextResults: SingleColumnWatchNextResults? = null
    ) {
        @Serializable
        data class SingleColumnWatchNextResults(
            val pivot: Pivot? = null,
            val results: Results? = null,
            val autoplay: Autoplay? = null,
            val conversationBar: ConversationBar? = null,
            val playlist: Playlist? = null
        ) {
            @Serializable
            data class Pivot(
                val pivot: NestedPivot? = null,
                val sectionListRenderer: NestedPivot? = null
            ) {
                @Serializable
                data class NestedPivot(
                    val contents: List<Content?>? = null
                ) {
                    @Serializable
                    data class Content(
                        val shelfRenderer: ShelfRenderer? = null
                    )
                }
            }

            @Serializable
            data class Results(
                val results: Results? = null
            ) {
                @Serializable
                data class Results(
                    val contents: List<Content?>? = null
                ) {
                    @Serializable
                    data class Content(
                        val itemSectionRenderer: ItemSectionRenderer? = null
                    ) {
                        @Serializable
                        data class ItemSectionRenderer(
                            val contents: List<Content?>? = null
                        ) {
                            @Serializable
                            data class Content(
                                val videoMetadataRenderer: VideoMetadataRenderer? = null,
                                val musicWatchMetadataRenderer: VideoMetadataRenderer? = null
                            )
                        }
                    }
                }
            }

            @Serializable
            data class Autoplay(
                val autoplay: Autoplay? = null
            ) {
                @Serializable
                data class Autoplay(
                    val sets: List<Set?>? = null,
                    val replayVideoRenderer: ItemWrapper? = null
                ) {
                    @Serializable
                    data class Set(
                        val autoplayVideoRenderer: NextVideoRenderer? = null,
                        val nextVideoRenderer: NextVideoRenderer? = null
                    )
                }
            }

            @Serializable
            data class ConversationBar(
                val liveChatRenderer: LiveChatRenderer? = null
            ) {
                @Serializable
                data class LiveChatRenderer(
                    val continuations: List<ContinuationItem?>? = null
                )
            }

            @Serializable
            data class Playlist(
                val playlist: PlaylistInfo? = null
            )
        }
    }

    @Serializable
    data class TransportControls(
        val transportControlsRenderer: ButtonStateItem? = null
    )

    @Serializable
    data class PlayerOverlays(
        val playerOverlayRenderer: PlayerOverlayRenderer? = null
    ) {
        @Serializable
        data class PlayerOverlayRenderer(
            val decoratedPlayerBarRenderer: DecoratedPlayerBar? = null
        ) {
            @Serializable
            data class DecoratedPlayerBar(
                val decoratedPlayerBarRenderer: DecoratedPlayerBarRenderer? = null
            ) {
                @Serializable
                data class DecoratedPlayerBarRenderer(
                    val playerBar: PlayerBar? = null
                ) {
                    @Serializable
                    data class PlayerBar(
                        val multiMarkersPlayerBarRenderer: MultiMarkersPlayerBarRenderer? = null
                    ) {
                        @Serializable
                        data class MultiMarkersPlayerBarRenderer(
                            val markersMap: List<MapItem?>? = null
                        ) {
                            @Serializable
                            data class MapItem(
                                val key: String? = null,
                                val value: Value? = null
                            ) {
                                @Serializable
                                data class Value(
                                    val chapters: List<ChapterItemWrapper?>? = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Serializable
    data class FrameworkUpdates(
        val entityBatchUpdate: EntityBatchUpdate? = null
    ) {
        @Serializable
        data class EntityBatchUpdate(
            val mutations: List<Mutation?>? = null
        ) {
            @Serializable
            data class Mutation(
                val payload: Payload? = null
            ) {
                @Serializable
                data class Payload(
                    val macroMarkersListEntity: MacroMarkersListEntity? = null
                ) {
                    @Serializable
                    data class MacroMarkersListEntity(
                        val markersList: MarkersList? = null
                    ) {
                        @Serializable
                        data class MarkersList(
                            val markers: List<ChapterItemWrapper?>? = null,
                            val markerType: String? = null
                        )
                    }
                }
            }
        }
    }
}