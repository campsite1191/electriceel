package com.campsite1191.cove.media.youtubeapi.search.v2.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.ItemWrapper

@Serializable
internal data class SearchSection(
    val title: String? = null,
    val nextPageKey: String? = null,
    val itemWrappers: List<ItemWrapper?>? = null
)