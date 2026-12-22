package com.campsite1191.cove.media.youtubeapi.chat.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.next.v2.gen.ContinuationItem

@Serializable
internal data class LiveChatResult(
    val continuationContents: ContinuationContents? = null
) {
    @Serializable
    data class ContinuationContents(
        val liveChatContinuation: LiveChatContinuation? = null
    ) {
        @Serializable
        data class LiveChatContinuation(
            val continuations: List<ContinuationItem?>? = null,
            val actions: List<LiveChatAction?>? = null
        )
    }
}
