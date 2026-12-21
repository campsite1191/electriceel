package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem

/**
 * An info card: its teaser and what it opens, paired up by position (see InfoCardsResult#getCards)
 */
class InfoCard internal constructor(teaser: InfoCardTeaser, target: InfoCardTarget) : InfoCardItem {
    private val mTeaser: InfoCardTeaser = teaser
    private val mLockup: InfoCardLockup? = target.getLockup()

    override val type: Int get() = mLockup?.getType() ?: -1

    override val teaser: String? get() = mTeaser.getMessage()

    override val title: String? get() = mLockup?.getTitle()

    override val metadata: String? get() = mLockup?.getMetadata()

    override val badge: String? get() = mLockup?.getBadge()

    override val imageUrl: String? get() = mLockup?.getImageUrl()

    override val videoId: String? get() = mLockup?.getVideoId()

    override val playlistId: String? get() = mLockup?.getPlaylistId()

    override val channelId: String? get() = mLockup?.getChannelId()

    override val url: String? get() = mLockup?.getUrl()

    override val startMs: Long get() = mTeaser.getStartMs()

    override val endMs: Long get() = mTeaser.getEndMs()

    override val teaserDurationMs: Long get() = mTeaser.getTeaserDurationMs()
}
