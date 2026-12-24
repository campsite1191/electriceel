package com.campsite1191.cove.model

import com.campsite1191.cove.util.helpers.Helpers

class BrowseSection(
    val id: Int,
    initialTitle: String?,
    initialType: Int,
    val resId: Int,
    val iconUrl: String?,
    val isAuthOnly: Boolean,
    val data: Any?
) {
    var title: String? = Helpers.abbreviate(initialTitle, MAX_TITLE_LENGTH_CHARS)
    var type: Int = initialType
    var isEnabled = true

    /**
     * Explains the section above its content
     */
    var message: String? = null

    constructor(id: Int, title: String?, type: Int, resId: Int) : this(id, title, type, resId, false)

    constructor(id: Int, title: String?, type: Int, iconUrl: String?) : this(id, title, type, iconUrl, false)

    constructor(id: Int, title: String?, type: Int, iconUrl: String?, isAuthOnly: Boolean) :
        this(id, title, type, -1, iconUrl, isAuthOnly, null)

    constructor(id: Int, title: String?, type: Int, iconUrl: String?, isAuthOnly: Boolean, data: Any?) :
        this(id, title, type, -1, iconUrl, isAuthOnly, data)

    constructor(id: Int, title: String?, type: Int, resId: Int, isAuthOnly: Boolean) :
        this(id, title, type, resId, null, isAuthOnly, null)

    constructor(id: Int, title: String?, type: Int, resId: Int, isAuthOnly: Boolean, data: Any?) :
        this(id, title, type, resId, null, isAuthOnly, data)

    /**
     * The section of a subscription group pinned to the sidebar (see ChannelGroupMenuProvider). Its id is a hash, as the other pinned ones.
     */
    fun isChannelGroup(): Boolean = (data as? Video)?.channelGroupId != null

    /**
     * The section of a playlist pinned to the sidebar (e.g. Liked videos, one kept on the device): its card has the playlist's id, or
     * is the playlist opened as a channel "VL" + its id (see Video.findPlaylistId). Its id is a hash, as the other pinned ones.
     */
    fun isPlaylist(): Boolean = (data as? Video)?.findPlaylistId() != null

    /**
     * Check reserved ids range for default (built-in) sections
     */
    fun isDefault(): Boolean = id < 30

    override fun equals(other: Any?): Boolean = other is BrowseSection && other.id == id

    companion object {
        const val TYPE_GRID = 0
        const val TYPE_ROW = 1
        const val TYPE_SETTINGS_GRID = 2
        const val TYPE_MULTI_GRID = 3
        const val TYPE_ERROR = 4
        const val TYPE_SHORTS_GRID = 5
        private const val MAX_TITLE_LENGTH_CHARS = 30
    }
}
