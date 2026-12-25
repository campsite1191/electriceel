package com.campsite1191.cove.media.youtubeapi.chat.gen

internal val LiveChatResult.actions get() = continuationContents?.liveChatContinuation?.actions
internal val LiveChatResult.continuation get() = continuationContents?.liveChatContinuation?.continuations?.getOrNull(0)
    ?.let { it.timedContinuationData ?: it.invalidationContinuationData }