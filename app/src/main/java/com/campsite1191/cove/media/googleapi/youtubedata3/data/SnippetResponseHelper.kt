package com.campsite1191.cove.media.googleapi.youtubedata3.data

private const val TYPE_VIDEO = "youtube#video"
private const val TYPE_CHANNEL = "youtube#channel"
private const val TYPE_PLAYLIST = "youtube#playlist"

internal val SnippetWrapper.titleProp: String? get() = snippet?.title
internal val SnippetWrapper.videoIdProp: String? get() = if (isVideo()) id else null
internal val SnippetWrapper.channelIdProp: String? get() = snippet?.channelId ?: id
internal val SnippetWrapper.playlistIdProp: String? get() = id
internal val SnippetWrapper.channelTitle: String? get() = snippet?.channelTitle ?: snippet?.title
internal val SnippetWrapper.publishedAt: String? get() = snippet?.publishedAt
internal val SnippetWrapper.description: String? get() = snippet?.description
internal val SnippetWrapper.channelUrl: String? get() = snippet?.customUrl
internal val SnippetWrapper.categoryId: String? get() = snippet?.categoryId
internal val SnippetWrapper.thumbnailUrl: String? get() = snippet?.thumbnails?.medium?.url
internal val SnippetWrapper.durationIso: String? get() = contentDetails?.duration
internal val SnippetWrapper.itemCount: Int? get() = contentDetails?.itemCount
internal val SnippetWrapper.viewCountProp: Long? get() = statistics?.viewCount?.toLongOrNull()
internal val SnippetWrapper.topics: List<String> get() = topicDetails?.topicCategories?.mapNotNull { it?.substringAfterLast('/')?.ifEmpty { null } } ?: emptyList()
private fun SnippetWrapper.isVideo() = kind == TYPE_VIDEO
private fun SnippetWrapper.isChannel() = kind == TYPE_CHANNEL
private fun SnippetWrapper.isPlaylist() = kind == TYPE_PLAYLIST
