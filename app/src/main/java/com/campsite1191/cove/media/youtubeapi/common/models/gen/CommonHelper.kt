package com.campsite1191.cove.media.youtubeapi.common.models.gen

import android.net.Uri
import android.util.Base64
import com.squareup.wire.ProtoReader
import okio.Buffer
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.util.helpers.DateHelper
import com.campsite1191.cove.media.youtubeapi.browse.gen.continuationToken
import com.campsite1191.cove.media.youtubeapi.browse.gen.thumbnailsProp
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.browse.gen.feedbackTokenProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.feedbackTokens
import com.campsite1191.cove.media.youtubeapi.browse.gen.items
import com.campsite1191.cove.media.youtubeapi.common.models.MetadataBadge
import com.campsite1191.cove.media.youtubeapi.next.gen.continuationToken

// A badge before the image
private const val BADGE_STYLE_LIVE = "LIVE"
private const val BADGE_STYLE_UPCOMING = "UPCOMING"
private const val BADGE_STYLE_SHORTS = "SHORTS"
private const val BADGE_STYLE_DEFAULT = "DEFAULT"
// A badge before the subtitle
private const val STATUS_STYLE_MOVIE = "BADGE_STYLE_TYPE_YPC" // This mark sometimes presents on regular videos (e.g. fundraiser mark)
private const val STATUS_STYLE_QUALITY = "BADGE_STYLE_TYPE_SIMPLE"
private const val STATUS_STYLE_LIVE = "BADGE_STYLE_TYPE_LIVE_NOW"
// A video only the channel's members watch, now or before everyone else: the label tells them apart ("Members only", "Members first",
// translated), the style is the same and isn't translated (see MediaItem#getMembersLabel)
private const val STATUS_STYLE_MEMBERS = MetadataBadge.STYLE_MEMBERS
private const val LOCKUP_BADGE_STYLE_MEMBERS = "BADGE_MEMBERS_ONLY"

///////////

internal val TextItem.textValue get() = runs?.joinToString("") { it?.text ?: it?.emoji?.textValue ?: "" } ?: simpleText ?: content
internal val TextItem.accessibilityLabel get() = accessibility?.accessibilityData?.label

/**
 * Use shortcut name as workaround to display custom emoji. Custom emoji are images.
 */
//fun LiveChatEmoji.getText() = if (isCustomEmoji == true) shortcuts?.getOrElse(0) { "" } else emojiId
/**
 * Use empty string as workaround to display custom emoji. Custom emoji are images.
 */
internal val LiveChatEmoji.textValue get() = if (isCustomEmoji == true) "" else emojiId

/**
 * Find optimal thumbnail for tv screen
 */
internal val ThumbnailItem.optimalResThumbnailUrl get() = (thumbnails ?: sources)?.lastOrNull()?.urlProp
internal val ThumbnailItem.highResThumbnailUrl get() = (thumbnails ?: sources)?.lastOrNull()?.urlProp
/**
 * Taller than wide, as the thumbnails of shorts are (e.g. 405x720): the first thumbnail with its size. Null when none has it.<br/>
 * For Java counterpart see: YouTubeHelper.isPortrait
 */
internal fun ThumbnailItem.isPortrait(): Boolean? = (thumbnails ?: sources)?.firstNotNullOfOrNull { thumbnail ->
    val width = thumbnail?.width?.toIntOrNull() ?: 0
    val height = thumbnail?.height?.toIntOrNull() ?: 0

    if (width > 0 && height > 0) height > width else null
}
internal val ThumbnailItem.Thumbnail.urlProp: String? get() {
    var newUrl = if (url?.startsWith("//") == true) "https:$url" else url

    newUrl = YouTubeHelper.avatarBlockFix(newUrl)

    return newUrl
}

////////

// A show (podcast). Unlike its "N episodes" badge, these aren't translated.
private const val GHOST_STATE_SHOW_PAGE = "GHOST_STATE_EPISODIC_SHOW_PAGE" // the show page it opens
private const val BADGE_ICON_SHOW = "BROADCAST" // the icon of the episode count of some (a playlist has PLAYLISTS, a live LIVE)
// A mix (a playlist YouTube makes from a video or an artist), whose badge is the translated "Mix"
private const val BADGE_ICON_MIX = "MIX"
// A playlist opened as a channel: "VL" + the playlist's id
private const val PLAYLIST_BROWSE_PREFIX = "VL"

internal fun BrowseEndpoint.isShowPage() = pageAnimation?.preloadPageConfig?.ghostState == GHOST_STATE_SHOW_PAGE

internal val NavigationEndpointItem.browseId get() = browseEndpoint?.browseId
internal val NavigationEndpointItem.channelHandle get() = browseEndpoint?.canonicalBaseUrl?.let { ServiceHelper.extractChannelHandle(it) }
internal val NavigationEndpointItem.paramsProp get() = browseEndpoint?.paramsProp ?: watchEndpoint?.params
/**
 * Without them for a playlist shown as a show (e.g. one its channel orders from the oldest, or a podcast): opened with them, its page
 * has only the "Top episodes for you" shelf, not the playlist's videos
 */
private val BrowseEndpoint.paramsProp get() = if (browseId?.startsWith(PLAYLIST_BROWSE_PREFIX) == true && isShowPage()) null else params
internal val NavigationEndpointItem.overlayToggleButton get() = overlayItems?.firstNotNullOfOrNull { it?.toggleButtonRenderer }
internal val NavigationEndpointItem.overlaySubscribeButton get() = overlayItems?.firstNotNullOfOrNull { it?.subscribeButtonRenderer }
internal fun NavigationEndpointItem.isSubscribed() = overlaySubscribeButton?.subscribed
internal val NavigationEndpointItem.continuations get() = overlayContent?.itemSectionRenderer?.continuations
    ?: engagementContents?.firstOrNull()?.itemSectionRenderer?.continuations
internal val NavigationEndpointItem.titleProp get() = overlayHeader?.title?.textValue
internal val NavigationEndpointItem.subtitle get() = overlayHeader?.subtitle?.textValue
internal val NavigationEndpointItem.startTimeSecondsProp get() = watchEndpoint?.startTimeSeconds
internal val NavigationEndpointItem.videoIdProp get() = watchEndpoint?.videoId ?: reelWatchEndpoint?.videoId
internal val NavigationEndpointItem.playlistIdProp get() = watchEndpoint?.playlistId ?: watchPlaylistEndpoint?.playlistId
internal val NavigationEndpointItem.indexProp get() = watchEndpoint?.index
internal val NavigationEndpointItem.feedbackTokenProp get() = 
    overlayItems?.firstNotNullOfOrNull {
        it?.compactLinkRenderer?.serviceEndpoint?.commandExecutorCommand?.feedbackTokenProp
    }
private val NavigationEndpointItem.overlayPanel get() = openPopupAction?.popup?.overlaySectionRenderer?.overlay
    ?.overlayTwoPanelRenderer?.actionPanel?.overlayPanelRenderer
private val NavigationEndpointItem.engagementPanel get() = showEngagementPanelEndpoint?.engagementPanel?.engagementPanelSectionListRenderer
private val NavigationEndpointItem.overlayContent get() = overlayPanel?.content
private val NavigationEndpointItem.overlayHeader get() = overlayPanel?.header?.overlayPanelHeaderRenderer
private val NavigationEndpointItem.overlayItems get() = overlayContent?.overlayPanelItemListRenderer?.items
private val NavigationEndpointItem.engagementContents get() = engagementPanel?.content?.sectionListRenderer?.contents
private val NavigationEndpointItem.query get() = searchEndpoint?.query

////////

private const val MENU_ICON_TYPE_NOT_INTERESTED = "NOT_INTERESTED"
private const val MENU_ICON_TYPE_REMOVE = "REMOVE"

internal val MenuWrapper.browseId get() = menuRenderer?.items?.firstNotNullOfOrNull { it?.browseId }
internal val MenuWrapper.playlistIdProp get() = menuRenderer?.items?.firstNotNullOfOrNull { it?.playlistIdProp }
internal val MenuWrapper.videoIdProp get() = menuRenderer?.items?.firstNotNullOfOrNull { it?.videoIdProp }
internal val MenuWrapper.notificationToken get() = menuRenderer?.items?.firstNotNullOfOrNull { it?.notificationToken }
internal val MenuWrapper.feedbackTokens: List<String?>? get() = menuRenderer?.items?.mapNotNull { it?.feedbackTokenProp }
// Filter by icon not robust. Icon item not always present.
internal val MenuWrapper.videoToken get() = menuRenderer?.items?.firstOrNull {
        it?.iconType == MENU_ICON_TYPE_NOT_INTERESTED
    }?.feedbackTokenProp
// Filter by icon not robust. Icon item not always present.
internal val MenuWrapper.channelToken get() = menuRenderer?.items?.firstOrNull {
        it?.iconType == MENU_ICON_TYPE_REMOVE
    }?.feedbackTokenProp

//////////

// gridVideoRenderer
internal val VideoItem.titleProp get() = title?.textValue ?: headline?.textValue
internal val VideoItem.videoIdProp get() = videoId
internal val VideoItem.thumbnailsProp get() = thumbnail
internal val VideoItem.movingThumbnails get() = richThumbnail?.movingThumbnailRenderer?.movingThumbnailDetails
// Not the members' badge: the card has its own label for it (see getMembersLabel)
internal val VideoItem.subTitle get() = badges?.firstOrNull { it?.metadataBadgeRenderer?.style != STATUS_STYLE_MEMBERS }?.metadataBadgeRenderer?.label
internal val VideoItem.membersLabelValue get() = badges?.firstNotNullOfOrNull { it?.metadataBadgeRenderer?.membersLabelValue }
internal val VideoItem.lengthTextProp get() = lengthText?.textValue
internal val VideoItem.percentWatched get() = thumbnailOverlays?.firstNotNullOfOrNull { it?.thumbnailOverlayResumePlaybackRenderer?.percentDurationWatched }
internal val VideoItem.startTimeSecondsProp get() = navigationEndpoint?.startTimeSecondsProp
internal val VideoItem.badgeText get() = thumbnailOverlays?.firstNotNullOfOrNull { it?.thumbnailOverlayTimeStatusRenderer?.text?.textValue } ?:
    badges?.firstNotNullOfOrNull { it?.liveBadge?.label?.textValue ?: it?.upcomingEventBadge?.label?.textValue }
internal val VideoItem.userName get() = shortBylineText?.textValue ?: longBylineText?.textValue
internal val VideoItem.publishedTimeTextProp get() = publishedTimeText?.textValue
internal val VideoItem.viewCountProp get() = shortViewCountText?.textValue ?: viewCountText?.textValue ?: videoInfo?.textValue
// No real date, just placeholder. We should do this themselves.
internal val VideoItem.upcomingEventTextProp get() = upcomingEventData?.upcomingEventText?.textValue
    ?.replace("DATE_PLACEHOLDER", DateHelper.toShortDate(upcomingEventData.startTimeMsValue, true, true, true))
internal val VideoItem.channelIdProp get() = 
    shortBylineText?.runs?.firstNotNullOfOrNull { it?.navigationEndpoint?.browseId } ?:
    longBylineText?.runs?.firstNotNullOfOrNull { it?.navigationEndpoint?.browseId } ?:
    menu?.browseId
internal val VideoItem.channelHandle get() = 
    shortBylineText?.runs?.firstNotNullOfOrNull { it?.navigationEndpoint?.channelHandle } ?:
    longBylineText?.runs?.firstNotNullOfOrNull { it?.navigationEndpoint?.channelHandle }
internal val VideoItem.playlistIdProp get() = navigationEndpoint?.playlistIdProp
internal val VideoItem.playlistIndex get() = navigationEndpoint?.indexProp
internal fun VideoItem.isLive(): Boolean = STATUS_STYLE_LIVE == statusStyle || BADGE_STYLE_LIVE == badgeStyle
internal fun VideoItem.isUpcoming() = BADGE_STYLE_UPCOMING == badgeStyle
internal fun VideoItem.isShorts() = BADGE_STYLE_SHORTS == badgeStyle
internal fun VideoItem.isMovie() = STATUS_STYLE_MOVIE == statusStyle && videoIdProp == null
internal val VideoItem.feedbackTokens get() = menu?.feedbackTokens
private val VideoItem.statusStyle get() = badges?.firstNotNullOfOrNull { it?.metadataBadgeRenderer?.style }
// Empty when the members' badge has no label, null for another badge (see MediaItem#getMembersLabel)
private val VideoItem.BadgeItem.MetadataBadgeRenderer.membersLabelValue get() = takeIf { it.style == STATUS_STYLE_MEMBERS }?.let { it.label ?: "" }
private val TileMetadataRenderer.Line.LineRenderer.Item.LineItemRenderer.Badge.MetadataBadgeRenderer.membersLabelValue get() = 
    takeIf { it.style == STATUS_STYLE_MEMBERS }?.let { it.label ?: "" }
private val VideoItem.badgeStyle get() = thumbnailOverlays?.firstNotNullOfOrNull { it?.thumbnailOverlayTimeStatusRenderer?.style }

////////////

internal val MusicItem.titleProp get() = primaryText?.textValue
internal val MusicItem.userName get() = secondaryText?.textValue
internal val MusicItem.thumbnailsProp get() = thumbnail
internal val MusicItem.videoIdProp get() = navigationEndpoint?.videoIdProp
internal val MusicItem.playlistIdProp get() = navigationEndpoint?.playlistIdProp
internal val MusicItem.badgeText get() = lengthText?.textValue
internal val MusicItem.lengthTextProp get() = lengthText?.textValue
internal val MusicItem.viewsAndPublishedProp get() = tertiaryText?.textValue
internal val MusicItem.channelIdProp get() = menu?.browseId
internal val MusicItem.playlistIndex get() = navigationEndpoint?.indexProp
internal val MusicItem.subTitle get() = null
internal val MusicItem.viewsCountText get() = null
internal val MusicItem.upcomingEventTextProp get() = null
internal fun MusicItem.isLive() = false
internal fun MusicItem.isUpcoming() = false

////////////

internal val RadioItem.titleProp get() = title?.textValue
internal val RadioItem.userName get() = subtitle?.textValue
internal val RadioItem.thumbnailsProp get() = thumbnail ?: thumbnailRenderer?.musicThumbnailRenderer?.thumbnail
internal val RadioItem.videoIdProp get() = navigationEndpoint?.videoIdProp ?: menu?.videoIdProp
internal val RadioItem.playlistIdProp get() = navigationEndpoint?.playlistIdProp ?: menu?.playlistIdProp
internal val RadioItem.badgeText get() = null
internal val RadioItem.lengthTextProp get() = null
internal val RadioItem.viewsAndPublishedProp get() = null
//internal fun RadioItem.getChannelId() = navigationEndpoint?.getBrowseId() ?: menu?.getBrowseId()
internal val RadioItem.channelIdProp get() = menu?.browseId
internal val RadioItem.playlistIndex get() = navigationEndpoint?.indexProp
internal val RadioItem.subTitle get() = null
internal val RadioItem.viewsCountText get() = null
internal val RadioItem.upcomingEventTextProp get() = null
internal fun RadioItem.isLive() = false
internal fun RadioItem.isUpcoming() = false

///////////

// 'tileRenderer.style' values:
private const val TILE_CONTENT_TYPE_UNDEFINED = "UNDEFINED"
private const val TILE_CONTENT_TYPE_CHANNEL = "TILE_CONTENT_TYPE_CHANNEL"
private const val TILE_CONTENT_TYPE_PLAYLIST = "TILE_CONTENT_TYPE_PLAYLIST"
private const val TILE_CONTENT_TYPE_VIDEO = "TILE_CONTENT_TYPE_VIDEO"
private const val TILE_CONTENT_TYPE_EDU = "TILE_CONTENT_TYPE_EDU" // a search query tile in Home section

// The fields of the click tracking params of a tile (see getSourceId)
private const val TRACKING_FIELD_SOURCE = 19 // a message
private const val TRACKING_FIELD_SOURCE_ID = 3 // a number in it

// 'tileRenderer.contentType' values:
private const val TILE_STYLE_DEFAULT = "TILE_STYLE_YTLR_DEFAULT"
private const val TILE_STYLE_SHORTS = "TILE_STYLE_YTLR_SHORTS"
private const val TILE_STYLE_QUERY = "TILE_STYLE_YTLR_EDU" // a search query tile in Home section
private const val TILE_STYLE_ROUND = "TILE_STYLE_YTLR_ROUND" // the avatar of a channel (the box art of a game is TILE_STYLE_YTLR_GAME)
private const val TILE_STYLE_WORMHOLE = "TILE_STYLE_YTLR_WORMHOLE_RECTANGULAR" // a tab of a channel's page: its icon and its name

// The icons of the tabs of a channel's page (see getChannelTab)
private const val TAB_ICON_VIDEOS = "MY_VIDEOS"
private const val TAB_ICON_SHORTS = "YOUTUBE_SHORTS_FILL_24"
private const val TAB_ICON_LIVE = "LIVE"
private const val TAB_ICON_PODCASTS = "BROADCAST"
private const val TAB_ICON_PLAYLISTS = "PLAYLISTS"
private const val TAB_ICON_RELEASES = "ALBUM"
private const val TAB_ICON_COURSES = "COURSE"

// The icon before a card's views or viewers ("182K", "7.2K watching"), since Dec 2026 (see getViewCountText)
private const val ICON_VIEWS = "PLAY_ARROW_OUTLINED"
// An item between the parts of a card's line before Dec 2026. Since then it's a blank one.
private const val LINE_BULLET = "•"
private val WHITESPACE = Regex("[\\s\\u00A0]+")

internal val TileItem.titleProp get() = metadata?.tileMetadataRenderer?.title?.textValue
    ?: header?.tileHeaderRenderer?.thumbnailOverlays?.firstNotNullOfOrNull { it?.tileMetadataRenderer?.title?.textValue }
    ?: header?.trackTileHeaderRenderer?.title?.textValue
    ?: showMenuCommand?.title?.textValue
internal val TileItem.subTitle get() = metadata?.tileMetadataRenderer?.lines
    ?.map { it?.lineRenderer?.items?.getOrNull(0)?.lineItemRenderer?.badge?.metadataBadgeRenderer?.takeIf { it.style != STATUS_STYLE_MEMBERS }?.label }
    ?.firstOrNull()
    ?: showMenuCommand?.subtitle?.textValue
internal val TileItem.badgeText get() = header?.tileHeaderRenderer?.thumbnailOverlays
    ?.firstNotNullOfOrNull { it?.thumbnailOverlayTimeStatusRenderer?.text?.textValue }
    ?: header?.trackTileHeaderRenderer?.duration?.textValue
/**
 * Of any item of any line: the members' badge may follow another (e.g. "New")
 */
internal val TileItem.membersLabelValue get() = metadata?.tileMetadataRenderer?.lines?.firstNotNullOfOrNull { line ->
    line?.lineRenderer?.items?.firstNotNullOfOrNull { it?.lineItemRenderer?.badge?.metadataBadgeRenderer?.membersLabelValue }
}
internal val TileItem.videoIdProp get() = onSelectCommand?.videoIdProp
internal val TileItem.playlistIdProp get() = onSelectCommand?.playlistIdProp ?: menuValue?.playlistIdProp
internal val TileItem.playlistIndex get() = 0
internal val TileItem.percentWatched get() = header?.tileHeaderRenderer?.thumbnailOverlays?.firstNotNullOfOrNull { it?.thumbnailOverlayResumePlaybackRenderer?.percentDurationWatched }
internal val TileItem.startTimeSecondsProp get() = onSelectCommand?.startTimeSecondsProp
internal val TileItem.userName get() = null
internal val TileItem.publishedTime get() = null
/**
 * The parts of the card's lines between bullets, as YouTube had them until Dec 2026: "FORMULA 1 • 182K views • 6 hours ago".<br/>
 * Now a card has one line, its parts between blank items, and the words are only in the labels: "FORMULA 1", the views' icon,
 * "182K" ("182 thousand views"), "6h ago" ("6 hours ago"; "4y ago" is "Streamed 4 years ago"). The app reads the parts (the
 * channel before the first bullet, the age for the Hide content setting, "Streamed"), so the words come back from the labels.
 * The lines before it (the channel, then "286K views", "•", "6 months ago") stay as they are.
 */
internal val TileItem.viewCountTextProp get() = 
    YouTubeHelper.createInfo(*metadata?.tileMetadataRenderer?.lines?.flatMap { it?.partsValue.orEmpty() }?.toTypedArray() ?: emptyArray())

private val TileMetadataRenderer.Line.partsValue: List<CharSequence> get() {
    val items = lineRenderer?.items?.mapNotNull { it?.lineItemRenderer } ?: return emptyList()
    // Blank items between the parts: the texts are short, the labels have the words
    val isCompact = items.any { it.text?.textValue?.let { text -> text.isNotEmpty() && text.isBlank() } == true }
    val parts = mutableListOf<CharSequence>()
    val words = mutableListOf<CharSequence>()
    var isViews = false

    fun endPart() {
        ServiceHelper.combineItems(" ", *words.toTypedArray())?.let { parts.add(it) }
        words.clear()
    }

    for (item in items) {
        item.icon?.let { isViews = it.iconType == ICON_VIEWS }
        val text = item.text ?: continue // a badge (e.g. "New") or an icon alone
        val value = text.textValue?.takeIf { it.isNotEmpty() } ?: continue // e.g. no runs

        if (value.isBlank() || value.trim() == LINE_BULLET) {
            endPart()
        } else {
            words.add(text.getFullText(isViews, isCompact))
            isViews = false
        }
    }

    endPart()

    return parts
}

/**
 * The views keep their number as shown with the word of the label ("182K" and "182 thousand views" are "182K views"). In the compact
 * line the other texts are their labels ("6h ago" is "6 hours ago").
 */
private fun TextItem.getFullText(isViews: Boolean, isCompact: Boolean): CharSequence {
    val text = textValue ?: ""
    val label = accessibilityLabel?.trim()?.takeIf { it.isNotEmpty() && it != text } ?: return text

    if (!isViews) {
        return if (isCompact) label else text
    }

    val word = label.split(WHITESPACE).last()

    return when {
        word == label || word.any { it.isDigit() } -> label // no word after the number (e.g. "18万次观看", "조회수 18만회")
        text.endsWith(word) -> text // "96K views", "7.2K watching"
        else -> "$text $word"
    }
}

internal val TileItem.upcomingEventTextProp get() = null
internal val TileItem.thumbnailsProp get() = header?.tileHeaderRenderer?.thumbnail ?: header?.trackTileHeaderRenderer?.thumbnail
internal val TileItem.movingThumbnails get() = header?.tileHeaderRenderer?.let { it.movingThumbnail ?: it.onFocusThumbnail }
internal val TileItem.movingThumbnailUrl get() = header?.tileHeaderRenderer?.movingThumbnail?.thumbnails?.getOrNull(0)?.url
// A suggestion under the player has no menu to take it from, only the channel link of its byline
internal val TileItem.channelIdProp get() = onSelectCommand?.browseId ?: menuValue?.browseId ?: metadata?.browseId
// The long-press menu subtitle has the form "Channel Name • @handle". Suggestions have a channel link in the metadata lines instead.
internal val TileItem.channelHandle get() = showMenuCommand?.subtitle?.textValue?.let { ServiceHelper.extractChannelHandle(it) }
    ?: metadata?.tileMetadataRenderer?.lines?.firstNotNullOfOrNull { it?.lineRenderer?.items?.firstNotNullOfOrNull {
        it?.lineItemRenderer?.text?.runs?.firstNotNullOfOrNull { it?.navigationEndpoint?.channelHandle } } }
internal val TileItem.channelParams get() = onSelectCommand?.paramsProp
internal val TileItem.feedbackTokens get() = menuValue?.feedbackTokens
internal val TileItem.engagementPanelEndpoint get() = onLongPressCommand?.showEngagementPanelEndpoint
internal fun TileItem.isLive() = BADGE_STYLE_LIVE == badgeStyle
internal val TileItem.contentTypeProp get() = contentType
internal val TileItem.richTextTileText get() = header?.richTextTileHeaderRenderer?.textContent?.get(0)?.textValue
internal val TileItem.continuationToken get() = onSelectCommand?.continuations?.continuationToken
internal fun TileItem.isUpcoming() = BADGE_STYLE_UPCOMING == badgeStyle
internal fun TileItem.isMovie() = STATUS_STYLE_MOVIE == statusStyle && videoIdProp == null // a movie has browseId instead of videoId
// A short opens in the shorts player, whatever its style and badge
internal fun TileItem.isShorts() = BADGE_STYLE_SHORTS == badgeStyle || TILE_STYLE_SHORTS == tileStyle || onSelectCommand?.reelWatchEndpoint != null
// On Home a show is a video tile (its latest episode) that opens the show page
internal fun TileItem.isShow() = onSelectCommand?.browseEndpoint?.isShowPage() == true || BADGE_ICON_SHOW == badgeIconType
internal fun TileItem.isMix() = BADGE_ICON_MIX == badgeIconType
/**
 * A station: a live stream that plays one video after another without end (e.g. "Station SC", an artist's, or a "24/7" radio), whose
 * badge is the translated "STATION". A live badge on a stack of thumbnails: a live stream has no stack, and a mix, a playlist or
 * a show has one without the live badge.
 */
internal fun TileItem.isStation() = BADGE_STYLE_LIVE == badgeStyle
        && header?.tileHeaderRenderer?.thumbnailOverlays?.any { it?.thumbnailOverlayStackingEffectRenderer != null } == true
/**
 * Where YouTube took the tile from: the same for each tile of a row of Home TV that's on every load (e.g. 198 for "Recently uploaded"),
 * in every language. Field 19, then 3 of the protobuf of its click tracking params.
 */
internal val TileItem.sourceId: Int? get() = onSelectCommand?.clickTrackingParams?.let { readTrackingSourceId(it) }

private fun readTrackingSourceId(params: String): Int? {
    val base64 = Uri.decode(params).replace('-', '+').replace('_', '/')
    val bytes = try {
        Base64.decode(base64, Base64.DEFAULT)
    } catch (e: IllegalArgumentException) {
        return null
    }

    val reader = ProtoReader(Buffer().write(bytes))

    return try {
        val outer = reader.beginMessage()
        var result: Int? = null

        while (true) {
            val tag = reader.nextTag()
            if (tag == -1) break

            if (tag == TRACKING_FIELD_SOURCE) {
                val inner = reader.beginMessage()

                while (true) {
                    val innerTag = reader.nextTag()
                    if (innerTag == -1) break

                    if (innerTag == TRACKING_FIELD_SOURCE_ID) {
                        result = reader.readVarint32()
                    } else {
                        reader.skip()
                    }
                }
                reader.endMessage(inner)
            } else {
                reader.skip()
            }
        }
        reader.endMessage(outer)
        result
    } catch (e: Exception) {
        null
    }
}
internal val TileItem.query get() = onSelectCommand?.query
private val TileItem.Header.badgeStyle get() = tileHeaderRenderer?.thumbnailOverlays?.firstNotNullOfOrNull { it?.thumbnailOverlayTimeStatusRenderer?.style }
private val TileItem.badgeIconType get() = header?.tileHeaderRenderer?.thumbnailOverlays
    ?.firstNotNullOfOrNull { it?.thumbnailOverlayTimeStatusRenderer?.icon?.iconType }
private val TileItem.Metadata.statusStyle get() = tileMetadataRenderer?.lines?.firstNotNullOfOrNull { it?.lineRenderer?.items?.firstNotNullOfOrNull { it?.lineItemRenderer?.badge?.metadataBadgeRenderer?.style } }
// The byline's channel link. A collaboration's opens the list of its channels instead, so it has none.
private val TileItem.Metadata.browseId get() = tileMetadataRenderer?.lines?.firstNotNullOfOrNull { it?.lineRenderer?.items?.firstNotNullOfOrNull {
    it?.lineItemRenderer?.text?.runs?.firstNotNullOfOrNull { it?.navigationEndpoint?.browseId } } }
private val TileItem.menuValue get() = menu ?: showMenuCommand?.menu
private val TileItem.tileStyle get() = style
private val TileItem.badgeStyle get() = header?.badgeStyle
private val TileItem.statusStyle get() = metadata?.statusStyle
private val TileItem.showMenuCommand get() = onLongPressCommand?.showMenuCommand

////////////

internal val PlaylistItem.titleProp get() = title?.textValue
internal val PlaylistItem.playlistIdProp get() = playlistId
internal val PlaylistItem.thumbnailsProp get() = thumbnail ?: thumbnails?.getOrNull(0)
internal val PlaylistItem.badgeText get() = videoCountText?.textValue

////////////

internal val ChannelItem.titleProp get() = title?.textValue
internal val ChannelItem.thumbnailsProp get() = thumbnail
internal val ChannelItem.channelIdProp get() = channelId
internal val ChannelItem.badgeText get() = videoCountText?.textValue
internal val ChannelItem.subTitle get() = subscriberCountText?.textValue

////////////

internal val ShortsItem.titleProp get() = overlayMetadata?.primaryText?.textValue
internal val ShortsItem.subTitle get() = overlayMetadata?.secondaryText?.textValue
internal val ShortsItem.videoIdProp get() = onTap?.innertubeCommand?.videoIdProp
internal val ShortsItem.thumbnailsProp get() = onTap?.innertubeCommand?.thumbnailsProp

////////////

internal const val LOCKUP_BADGE_STYLE_LIVE = "THUMBNAIL_OVERLAY_BADGE_STYLE_LIVE"
private const val LOCKUP_CONTENT_TYPE_CHANNEL = "LOCKUP_CONTENT_TYPE_CHANNEL"
private const val LOCKUP_CONTENT_TYPE_PODCAST = "LOCKUP_CONTENT_TYPE_PODCAST"
private const val LOCKUP_CONTENT_TYPE_SHORT = "LOCKUP_CONTENT_TYPE_SHORT"
private const val LOCKUP_CONTENT_TYPE_STATION = "LOCKUP_CONTENT_TYPE_STATION"

internal val LockupItem.titleProp get() = metadata?.lockupMetadataViewModel?.title?.textValue
internal val LockupItem.subTitle get() = YouTubeHelper.createInfo(
    *metadataRows?.mapNotNull {
        it?.metadataParts?.mapNotNull { it?.text?.textValue } }?.flatten()?.toTypedArray() ?: emptyArray<String>()
)
internal val LockupItem.videoIdProp get() = rendererContext?.videoIdProp
internal val LockupItem.playlistIdProp get() = rendererContext?.playlistIdProp
internal val LockupItem.thumbnailsProp get() = thumbnailView?.image
internal val LockupItem.badgeText get() = badge?.text
internal fun LockupItem.isLive() = Helpers.equalsAny(badge?.badgeStyle, BADGE_STYLE_LIVE, LOCKUP_BADGE_STYLE_LIVE)
internal val LockupItem.percentWatched get() = overlays?.firstNotNullOfOrNull {
    it?.thumbnailBottomOverlayViewModel?.progressBar?.thumbnailOverlayProgressBarViewModel?.startPercent }
// The video without a badge, probably Watch again
internal fun LockupItem.isEmpty() = percentWatched == 100 && badgeText == null
internal val LockupItem.feedbackTokens get() = 
    metadata?.lockupMetadataViewModel?.menuButton?.buttonViewModel?.onTap?.innertubeCommand?.feedbackTokens
/**
 * A channel's opens it. A video's (e.g. of TV search) is only in "Go to channel" of its long-press menu.
 */
internal val LockupItem.channelIdProp get() = rendererContext?.browseId ?: rendererContext?.showMenuCommand?.menu?.browseId
internal fun LockupItem.isChannel() = contentType == LOCKUP_CONTENT_TYPE_CHANNEL
/**
 * A channel's handle, from its long-press menu subtitle "@handle". A video's has only the channel name.
 */
internal val LockupItem.channelHandle get() = takeIf { it.isChannel() }?.rendererContext?.showMenuCommand
    ?.subtitle?.textValue?.let { ServiceHelper.extractChannelHandle(it) }
/**
 * A short of a row of videos (e.g. on Home TV) has a landscape thumbnail and no duration, so only its type or the shorts player it opens tells.
 */
internal fun LockupItem.isShorts() = contentType == LOCKUP_CONTENT_TYPE_SHORT || rendererContext?.onTapCommand?.reelWatchEndpoint != null
internal fun LockupItem.isDateMissing() = metadataRows.isNullOrEmpty()
internal val LockupItem.membersLabelValue get() = metadataRows?.firstNotNullOfOrNull { row ->
    row?.badges?.firstNotNullOfOrNull { it?.badgeViewModel?.takeIf { it.badgeStyle == LOCKUP_BADGE_STYLE_MEMBERS }?.let { it.badgeText ?: "" } }
}
internal fun LockupItem.isShow() = contentType == LOCKUP_CONTENT_TYPE_PODCAST || rendererContext?.onTapCommand?.browseEndpoint?.isShowPage() == true
// TV search gives mixes as lockups, with the same icon as the tiles of Home
internal fun LockupItem.isMix() = BADGE_ICON_MIX == badge?.icon?.sources?.firstNotNullOfOrNull { it?.clientResource?.imageName }
// TV search gives stations as lockups of a type of their own (see TileItem.isStation)
internal fun LockupItem.isStation() = contentType == LOCKUP_CONTENT_TYPE_STATION
private val LockupItem.badge get() = overlays?.firstNotNullOfOrNull { it?.thumbnailOverlayBadgeViewModel?.thumbnailBadges
    ?: it?.thumbnailBottomOverlayViewModel?.badges }?.firstNotNullOfOrNull { it?.thumbnailBadgeViewModel }
private val LockupItem.overlays get() = thumbnailView?.overlays
private val LockupItem.metadataRows get() = metadata?.lockupMetadataViewModel?.metadata?.contentMetadataViewModel?.metadataRows
private val LockupItem.thumbnailView get() = contentImage?.thumbnailViewModel ?: contentImage?.collectionThumbnailViewModel?.primaryThumbnail?.thumbnailViewModel

////////////

private val ItemWrapper.videoItem get() = gridVideoRenderer ?: videoRenderer ?: pivotVideoRenderer ?: compactVideoRenderer ?: reelItemRenderer ?: playlistVideoRenderer
private val ItemWrapper.musicItem get() = tvMusicVideoRenderer
private val ItemWrapper.channelItem get() = gridChannelRenderer ?: pivotChannelRenderer ?: compactChannelRenderer
private val ItemWrapper.playlistItem get() = gridPlaylistRenderer ?: pivotPlaylistRenderer ?: compactPlaylistRenderer ?: playlistRenderer
private val ItemWrapper.radioItem get() = gridRadioRenderer ?: pivotRadioRenderer ?: compactRadioRenderer ?: musicTwoRowItemRenderer
private val ItemWrapper.tileItem get() = tileRenderer
private val ItemWrapper.continuationItem get() = continuationItemRenderer
private val ItemWrapper.shortsItem get() = shortsLockupViewModel
private val ItemWrapper.lockupItem get() = lockupViewModel

internal val ItemWrapper.typeValue: Int get() {
    if (channelItem != null)
        return MediaItem.TYPE_CHANNEL
    if (playlistItem != null)
        return MediaItem.TYPE_PLAYLIST
    if (radioItem != null)
        return MediaItem.TYPE_PLAYLIST
    if (videoItem != null)
        return MediaItem.TYPE_VIDEO
    if (musicItem != null)
        return MediaItem.TYPE_MUSIC
    if (tileItem != null)
        return when (tileItem?.contentTypeProp) {
            TILE_CONTENT_TYPE_CHANNEL -> MediaItem.TYPE_CHANNEL
            TILE_CONTENT_TYPE_PLAYLIST -> MediaItem.TYPE_PLAYLIST
            TILE_CONTENT_TYPE_VIDEO -> MediaItem.TYPE_VIDEO
            else -> MediaItem.TYPE_UNDEFINED
        }

    return MediaItem.TYPE_UNDEFINED
}

/**
 * The name of a channel item (e.g. a result of a channel search) or null for the other items
 */
internal val ItemWrapper.channelNameValue get() = channelItem?.titleProp
    ?: tileItem?.takeIf { it.contentTypeProp == TILE_CONTENT_TYPE_CHANNEL }?.titleProp
    ?: lockupItem?.takeIf { it.isChannel() }?.titleProp

/**
 * A channel shown as its avatar, e.g. in "Top channels you watch". Not a game of "Top live games", whose tile is a channel too.
 */
internal fun ItemWrapper.isChannelAvatar() = tileItem?.let { it.contentTypeProp == TILE_CONTENT_TYPE_CHANNEL && it.style == TILE_STYLE_ROUND } ?: false

/**
 * The tab of a channel's page a tile opens (the row of Videos, Shorts, Live, Podcasts, Courses, Releases and Playlists at the end of
 * the page), one of MediaItem.CHANNEL_TAB_*: its icon, which isn't translated, unlike its name
 */
internal val ItemWrapper.channelTab: Int get() = tileItem
    ?.takeIf { it.contentTypeProp == TILE_CONTENT_TYPE_CHANNEL && it.style == TILE_STYLE_WORMHOLE }
    ?.let {
        when (it.iconType) {
            TAB_ICON_VIDEOS -> MediaItem.CHANNEL_TAB_VIDEOS
            TAB_ICON_SHORTS -> MediaItem.CHANNEL_TAB_SHORTS
            TAB_ICON_LIVE -> MediaItem.CHANNEL_TAB_LIVE
            TAB_ICON_PODCASTS -> MediaItem.CHANNEL_TAB_PODCASTS
            TAB_ICON_PLAYLISTS -> MediaItem.CHANNEL_TAB_PLAYLISTS
            TAB_ICON_RELEASES -> MediaItem.CHANNEL_TAB_RELEASES
            TAB_ICON_COURSES -> MediaItem.CHANNEL_TAB_COURSES
            else -> MediaItem.CHANNEL_TAB_OTHER
        }
    } ?: MediaItem.CHANNEL_TAB_NONE

// The icon in the lines of a tile without an image (see getChannelTab)
private val TileItem.iconType get() = header?.tileHeaderRenderer?.thumbnailOverlays?.firstNotNullOfOrNull { it?.tileMetadataRenderer }
    ?.lines?.firstNotNullOfOrNull { line -> line?.lineRenderer?.items?.firstNotNullOfOrNull { it?.lineItemRenderer?.icon?.iconType } }

/**
 * A topic that opens a search, e.g. in "Explore more topics". It has a thumbnail and the topic, no video.
 */
internal fun ItemWrapper.isSearchTopic() = tileItem?.contentTypeProp == TILE_CONTENT_TYPE_EDU

internal val ItemWrapper.videoIdProp get() = videoItem?.videoIdProp ?: musicItem?.videoIdProp ?: tileItem?.videoIdProp ?: radioItem?.videoIdProp
    ?: shortsItem?.videoIdProp ?: lockupItem?.videoIdProp
internal val ItemWrapper.titleProp get() = videoItem?.titleProp ?: musicItem?.titleProp ?: tileItem?.titleProp ?: playlistItem?.titleProp
    ?: channelItem?.titleProp ?: radioItem?.titleProp ?: shortsItem?.titleProp ?: lockupItem?.titleProp
internal val ItemWrapper.subTitle get() = videoItem?.subTitle ?: musicItem?.subTitle ?: tileItem?.subTitle
    ?: channelItem?.subTitle ?: shortsItem?.subTitle ?: lockupItem?.subTitle
internal val ItemWrapper.thumbnailsProp get() = videoItem?.thumbnailsProp ?: musicItem?.thumbnailsProp ?: tileItem?.thumbnailsProp
    ?: playlistItem?.thumbnailsProp ?: channelItem?.thumbnailsProp ?: radioItem?.thumbnailsProp ?: shortsItem?.thumbnailsProp ?: lockupItem?.thumbnailsProp
internal val ItemWrapper.movingThumbnails get() = videoItem?.movingThumbnails ?: tileItem?.movingThumbnails
internal val ItemWrapper.lengthTextProp get() = videoItem?.lengthTextProp ?: musicItem?.lengthTextProp ?: tileItem?.badgeText
internal val ItemWrapper.badgeText get() = videoItem?.badgeText ?: musicItem?.badgeText ?: tileItem?.badgeText
?: playlistItem?.badgeText ?: channelItem?.badgeText ?: lockupItem?.badgeText
internal val ItemWrapper.percentWatched get() = videoItem?.percentWatched ?: tileItem?.percentWatched ?: lockupItem?.percentWatched
internal val ItemWrapper.startTimeSecondsProp get() = videoItem?.startTimeSecondsProp ?: tileItem?.startTimeSecondsProp
internal val ItemWrapper.userName get() = videoItem?.userName ?: musicItem?.userName ?: tileItem?.userName
    ?: radioItem?.userName
internal val ItemWrapper.publishedTime get() = videoItem?.publishedTimeTextProp ?: musicItem?.viewsAndPublishedProp ?: tileItem?.publishedTime
internal val ItemWrapper.viewCountTextProp get() = videoItem?.viewCountProp ?: musicItem?.viewsCountText ?: tileItem?.viewCountTextProp
internal val ItemWrapper.upcomingEventTextProp get() = videoItem?.upcomingEventTextProp ?: musicItem?.upcomingEventTextProp
    ?: tileItem?.upcomingEventTextProp
internal val ItemWrapper.playlistIdProp get() = videoItem?.playlistIdProp ?: musicItem?.playlistIdProp ?: tileItem?.playlistIdProp ?: lockupItem?.playlistIdProp
    ?: playlistItem?.playlistIdProp ?: radioItem?.playlistIdProp
internal val ItemWrapper.channelIdProp get() = videoItem?.channelIdProp ?: musicItem?.channelIdProp ?: tileItem?.channelIdProp
    ?: channelItem?.channelIdProp ?: radioItem?.channelIdProp ?: lockupItem?.channelIdProp
internal val ItemWrapper.channelHandle get() = videoItem?.channelHandle ?: tileItem?.channelHandle ?: lockupItem?.channelHandle
internal val ItemWrapper.channelParams get() = tileItem?.channelParams
internal val ItemWrapper.playlistIndex get() = videoItem?.playlistIndex ?: musicItem?.playlistIndex ?: tileItem?.playlistIndex
internal fun ItemWrapper.isLive() = videoItem?.isLive() ?: musicItem?.isLive() ?: tileItem?.isLive() ?: lockupItem?.isLive() ?: false
internal fun ItemWrapper.isUpcoming() = videoItem?.isUpcoming() ?: musicItem?.isUpcoming() ?: tileItem?.isUpcoming() ?: false
internal fun ItemWrapper.isMovie() = videoItem?.isMovie() ?: tileItem?.isMovie() ?: false
internal fun ItemWrapper.isShow() = tileItem?.isShow() ?: lockupItem?.isShow() ?: false
internal val ItemWrapper.membersLabelValue get() = videoItem?.membersLabelValue ?: tileItem?.membersLabelValue ?: lockupItem?.membersLabelValue
internal fun ItemWrapper.isMix() = tileItem?.isMix() ?: lockupItem?.isMix() ?: false
internal fun ItemWrapper.isStation() = tileItem?.isStation() ?: lockupItem?.isStation() ?: false
internal val ItemWrapper.sourceId get() = tileItem?.sourceId
internal fun ItemWrapper.isShorts() = reelItemRenderer != null || shortsLockupViewModel != null || videoItem?.isShorts() ?: tileItem?.isShorts()
    ?: lockupItem?.isShorts() ?: false
/**
 * No date comes with the item: a shelf of shorts gives the channel (TV tile without lines) or the views (web lockup) only,
 * or nothing at all (TV lockup without rows).
 * A short of a playlist or of a row of videos has the views and the date in its lines (TV) or its video info (web).
 */
internal fun ItemWrapper.isDateMissing() = shortsLockupViewModel != null || videoItem?.let { it.publishedTimeTextProp == null && it.videoInfo == null }
    ?: tileItem?.let { it.metadata?.tileMetadataRenderer?.lines.isNullOrEmpty() } ?: lockupItem?.isDateMissing() ?: false
internal val ItemWrapper.descriptionText get() = tileItem?.richTextTileText
internal val ItemWrapper.continuationToken get() = tileItem?.continuationToken ?: continuationItem?.continuationToken
internal val ItemWrapper.feedbackTokenProp get() = feedbackTokens?.getOrNull(0)
internal val ItemWrapper.feedbackToken2 get() = feedbackTokens?.getOrNull(1)
internal val ItemWrapper.feedbackEndpointValue get() = tileItem?.engagementPanelEndpoint?.let {
    if (it.identifier?.tag != null && it.globalConfiguration?.params != null)
        it.identifier.tag to it.globalConfiguration.params
    else null
}
internal fun ItemWrapper.isEmpty() = lockupItem?.isEmpty() ?: false
internal val ItemWrapper.query get() = tileItem?.query
private val ItemWrapper.feedbackTokens get() = videoItem?.feedbackTokens ?: tileItem?.feedbackTokens ?: lockupItem?.feedbackTokens

/////

internal val DefaultServiceEndpoint.channelIdsValue get() = subscribeEndpoint?.channelIds
internal val DefaultServiceEndpoint.paramsProp get() = subscribeEndpoint?.params
private val DefaultServiceEndpoint.subscribeEndpoint get() = authDeterminedCommand?.authenticatedCommand?.subscribeEndpoint

/////

internal val ToggledServiceEndpoint.paramsProp get() = subscribeEndpoint?.params ?: unsubscribeEndpoint?.params ?: performCommentActionEndpoint?.action

/////

internal val ToggleButtonRenderer.paramsProp get() = defaultServiceEndpoint?.paramsProp ?: toggledServiceEndpoint?.paramsProp
internal val ToggleButtonRenderer.defaultParams get() = defaultServiceEndpoint?.paramsProp
internal val ToggleButtonRenderer.toggleParams get() = toggledServiceEndpoint?.paramsProp

//////

internal val SubscribeButtonRenderer.paramsProp get() = serviceEndpoints?.firstNotNullOfOrNull { it?.paramsProp } ?: onSubscribeEndpoints?.firstNotNullOfOrNull { it?.paramsProp }

//////

internal val VideoItem.UpcomingEvent.startTimeMsValue get() = startTime?.toLong()?.let { it * 1_000 } ?: -1

//////

internal val IconItem.typeValue get() = iconType

//////

internal val MenuItem.iconType get() = menuServiceItemRenderer?.icon?.typeValue
internal val MenuItem.feedbackTokenProp get() = menuServiceItemRenderer?.serviceEndpoint?.feedbackEndpoint?.feedbackToken
    ?: menuServiceItemRenderer?.command?.feedbackTokenProp
internal val MenuItem.notificationToken get() = menuServiceItemRenderer?.serviceEndpoint?.recordNotificationInteractionsEndpoint?.serializedInteractionsRequest
internal val MenuItem.browseId get() = menuNavigationItemRenderer?.navigationEndpoint?.browseId
internal val MenuItem.playlistIdProp get() = menuNavigationItemRenderer?.navigationEndpoint?.playlistIdProp
internal val MenuItem.videoIdProp get() = menuNavigationItemRenderer?.navigationEndpoint?.videoIdProp

//////

internal val NotificationPreferenceButton.items get() = subscriptionNotificationToggleButtonRenderer?.states?.filter { it?.stateParams != null }
internal val NotificationPreferenceButton.currentStateId get() = subscriptionNotificationToggleButtonRenderer?.currentStateId ?: -1
/**
 * Among the states of [getItems]: All, Personalized and None
 */
internal val NotificationPreferenceButton.currentStateIndex get() = items?.indexOfFirst { it?.stateId == currentStateId }?.takeIf { it != -1 }
internal val NotificationStateItem.titleProp get() = inlineMenuButton?.buttonRenderer?.text?.textValue
internal val NotificationStateItem.stateId get() = stateId
internal val NotificationStateItem.stateParams get() = inlineMenuButton?.buttonRenderer?.serviceEndpoint?.modifyChannelNotificationPreferenceEndpoint?.params

//////

private const val SERVICE_SUGGEST = "SUGGEST"
private const val SERVICE_GFEEDBACK = "GFEEDBACK"

private const val KEY_E = "e"
private const val KEY_LOGGED_IN = "logged_in"
private const val KEY_SUGGESTXP = "sugexp"
private const val KEY_SUGGEST_TOKEN = "suggest_token"

internal val ResponseContext.suggestToken: String? get() = serviceTrackingParams?.firstNotNullOfOrNull {
    if (it?.service == SERVICE_SUGGEST) {
        it.params?.firstOrNull { it?.key == KEY_SUGGEST_TOKEN }?.value
    } else null
}

/**
 * The response is a signed-in account's: not one sent without its sign-in (e.g. its token couldn't be refreshed)
 */
internal fun ResponseContext.isLoggedIn(): Boolean = serviceTrackingParams?.any {
    it?.service == SERVICE_GFEEDBACK && it.params?.any { param -> param?.key == KEY_LOGGED_IN && param.value == "1" } == true
} == true

//////

internal val RendererContext.videoIdProp get() = onTapCommand?.videoIdProp
internal val RendererContext.playlistIdProp get() = onTapCommand?.playlistIdProp
internal val RendererContext.browseId get() = onTapCommand?.browseId
internal val RendererContext.continuationToken get() = onTapCommand?.continuationToken
internal val RendererContext.feedbackTokenProp get() = onTapCommand?.feedbackTokenProp
private val RendererContext.onTapCommand get() = commandContext?.onTap?.innertubeCommand
private val RendererContext.showMenuCommand get() = commandContext?.onLongPress?.innertubeCommand?.showMenuCommand

///////

internal val InnertubeCommand.videoIdProp get() = watchEndpoint?.videoId ?: reelWatchEndpoint?.videoId
internal val InnertubeCommand.playlistIdProp get() = watchEndpoint?.playlistId
internal val InnertubeCommand.browseId get() = browseEndpoint?.browseId
internal val InnertubeCommand.continuationToken get() = continuationCommand?.token ?: commandExecutorCommand?.continuationToken
internal val InnertubeCommand.thumbnailsProp get() = reelWatchEndpoint?.thumbnailsProp
internal val InnertubeCommand.feedbackTokenProp get() = feedbackEndpoint?.feedbackToken
    ?: openPopupAction?.overlayPanelRenderer?.commandExecutorCommand?.feedbackTokenProp
internal val InnertubeCommand.feedbackTokens get() = showSheetCommand?.feedbackTokens
internal val InnertubeCommand.items get() = showSheetCommand?.items

///////

internal val PopupActionItem.overlayPanelRenderer get() = popup?.overlaySectionRenderer?.overlay?.overlayTwoPanelRenderer?.actionPanel?.overlayPanelRenderer

///////

internal val OverlayPanelRenderer.commandExecutorCommand get() = 
    content?.overlayPanelItemListRenderer?.items?.firstNotNullOfOrNull { it?.compactLinkRenderer?.serviceEndpoint?.commandExecutorCommand }
