package com.campsite1191.cove.media.youtubeapi.next.v2.gen

import kotlinx.serialization.Serializable

@Serializable
internal data class DislikesResult(
    val id: String? = null,
    val dateCreated: String? = null,
    val likes: Int? = null,
    val dislikes: Int? = null,
    val rating: Float? = null,
    val viewCount: Long? = null, // should be long
    val deleted: Boolean? = null
)
