package com.campsite1191.cove.media.youtubeapi.comments.gen

import com.campsite1191.cove.media.youtubeapi.next.v2.gen.ContinuationItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
internal data class CommentsResult(
    val continuationContents: ContinuationContents? = null,
    /**
     * The web's way of sending comments, not the TV's: read only to tell an answer that came that way (see
     * CommentGroupImpl#getEmptyReason)
     */
    val onResponseReceivedEndpoints: List<JsonElement?>? = null
) {
    @Serializable
    data class ContinuationContents(
        val itemSectionContinuation: ItemSectionContinuation? = null
    ) {
        @Serializable
        data class ItemSectionContinuation(
            val contents: List<CommentItemWrapper?>? = null,
            val continuations: List<ContinuationItem?>? = null
        )
    }
}