package com.campsite1191.cove.media.googleapi.youtubedata3.impl

import com.campsite1191.cove.media.googleapi.youtubedata3.data.*
import com.campsite1191.cove.media.googleapi.youtubedata3.data.SnippetWrapper
import com.campsite1191.cove.media.googleapi.youtubedata3.data.channelIdProp
import com.campsite1191.cove.media.googleapi.youtubedata3.data.channelTitle
import com.campsite1191.cove.media.googleapi.youtubedata3.data.durationIso
import com.campsite1191.cove.media.googleapi.youtubedata3.data.itemCount
import com.campsite1191.cove.media.googleapi.youtubedata3.data.playlistIdProp
import com.campsite1191.cove.media.googleapi.youtubedata3.data.publishedAt
import com.campsite1191.cove.media.googleapi.youtubedata3.data.thumbnailUrl
import com.campsite1191.cove.media.googleapi.youtubedata3.data.titleProp
import com.campsite1191.cove.media.googleapi.youtubedata3.data.videoIdProp

internal class ItemMetadataImpl(private val snippetWrapper: SnippetWrapper) : ItemMetadata {
    override val title: String? by lazy { snippetWrapper.titleProp }
    override val cardImageUrl: String? by lazy { snippetWrapper.thumbnailUrl }
    override val channelId: String? by lazy { snippetWrapper.channelIdProp }
    override val videoId: String? by lazy { snippetWrapper.videoIdProp }
    override val playlistId: String? by lazy { snippetWrapper.playlistIdProp }
    override val channelTitle: String? by lazy { snippetWrapper.channelTitle }
    override val publishedAt: String? by lazy { snippetWrapper.publishedAt }
    override val durationIso: String? by lazy { snippetWrapper.durationIso }
    override val itemCount: Int? by lazy { snippetWrapper.itemCount }
}
