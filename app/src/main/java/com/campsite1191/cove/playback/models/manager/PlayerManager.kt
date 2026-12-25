package com.campsite1191.cove.playback.models.manager

import com.campsite1191.cove.model.Video

// is paused, position, tracks (audio, video, subs), codecs, aspect, speed
// title, subtitle (description), subscribed/liked nums, published date, toggle buttons, simple buttons
interface PlayerManager :
    PlayerEngine,
    PlayerUI {
    fun updateVideo(item: Video?)
    val videoProp: Video?
    fun finish()
    fun finishReally()
    fun showBackground(url: String?)
    fun showBackgroundColor(colorResId: Int)
    fun resetPlayerState()
    fun isEmbed(): Boolean

    /**
     * A card's preview played without its sound: it doesn't keep the screen on. One with its sound does, as the player does.
     */
    fun isEmbedMuted(): Boolean
}
