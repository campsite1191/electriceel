package com.liskovsoft.youtubeapi.next.infocards

import com.liskovsoft.mediaserviceinterfaces.data.InfoCardItem

/**
 * An info card: its teaser and what it opens, paired up by position (see InfoCardsResult#getCards)
 */
class InfoCard internal constructor(teaser: InfoCardTeaser, target: InfoCardTarget) : InfoCardItem {
    private val mTeaser: InfoCardTeaser = teaser
    private val mLockup: InfoCardLockup? = target.getLockup()

    override fun getType(): Int = mLockup?.getType() ?: -1

    override fun getTeaser(): String? = mTeaser.getMessage()

    override fun getTitle(): String? = mLockup?.getTitle()

    override fun getMetadata(): String? = mLockup?.getMetadata()

    override fun getBadge(): String? = mLockup?.getBadge()

    override fun getImageUrl(): String? = mLockup?.getImageUrl()

    override fun getVideoId(): String? = mLockup?.getVideoId()

    override fun getPlaylistId(): String? = mLockup?.getPlaylistId()

    override fun getChannelId(): String? = mLockup?.getChannelId()

    override fun getUrl(): String? = mLockup?.getUrl()

    override fun getStartMs(): Long = mTeaser.getStartMs()

    override fun getEndMs(): Long = mTeaser.getEndMs()

    override fun getTeaserDurationMs(): Long = mTeaser.getTeaserDurationMs()
}
