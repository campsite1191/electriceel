package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem

/**
 * An info card: its teaser and what it opens, paired up by position (see InfoCardsResult#getCards)
 */
class InfoCard internal constructor(teaser: InfoCardTeaser, target: InfoCardTarget) : InfoCardItem {
    private val teaserValue: InfoCardTeaser = teaser
    private val lockup: InfoCardLockup? = target.lockup

    override val type: Int get() = lockup?.typeValue ?: -1

    override val teaser: String? get() = teaserValue.messageProp

    override val title: String? get() = lockup?.titleProp

    override val metadata: String? get() = lockup?.metadataProp

    override val badge: String? get() = lockup?.badge

    override val imageUrl: String? get() = lockup?.imageUrl

    override val videoId: String? get() = lockup?.videoIdProp

    override val playlistId: String? get() = lockup?.playlistIdProp

    override val channelId: String? get() = lockup?.channelIdProp

    override val url: String? get() = lockup?.urlProp

    override val startMs: Long get() = teaserValue.startMs

    override val endMs: Long get() = teaserValue.endMsProp

    override val teaserDurationMs: Long get() = teaserValue.teaserDurationMsProp
}
