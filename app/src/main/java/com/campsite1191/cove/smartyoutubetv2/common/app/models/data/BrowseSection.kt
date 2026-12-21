package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

import androidx.annotation.Nullable
import com.campsite1191.cove.sharedutils.helpers.Helpers

class BrowseSection(
    val id: Int,
    title: String?,
    type: Int,
    private val mResId: Int,
    private val mIconUrl: String?,
    private val mIsAuthOnly: Boolean,
    private val mData: Any?
) {
    private var mTitle: String? = Helpers.abbreviate(title, MAX_TITLE_LENGTH_CHARS)
    private var mType: Int = type
    private var mEnabled = true
    private var mMessage: String? = null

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

    fun getTitle(): String? = mTitle

    fun setTitle(title: String?) {
        mTitle = title
    }

    fun getType(): Int = mType

    fun setType(type: Int) {
        mType = type
    }

    fun getResId(): Int = mResId

    fun getIconUrl(): String? = mIconUrl

    fun isAuthOnly(): Boolean = mIsAuthOnly

    fun setEnabled(enabled: Boolean) {
        mEnabled = enabled
    }

    fun isEnabled(): Boolean = mEnabled

    fun getData(): Any? = mData

    /**
     * Explains the section above its content
     */
    fun setMessage(message: String?) {
        mMessage = message
    }

    @Nullable
    fun getMessage(): String? = mMessage

    /**
     * The section of a subscription group pinned to the sidebar (see ChannelGroupMenuProvider). Its id is a hash, as the other pinned ones.
     */
    fun isChannelGroup(): Boolean = (mData as? Video)?.channelGroupId != null

    /**
     * The section of a playlist pinned to the sidebar (e.g. Liked videos, one kept on the device): its card has the playlist's id, or
     * is the playlist opened as a channel "VL" + its id (see Video.findPlaylistId). Its id is a hash, as the other pinned ones.
     */
    fun isPlaylist(): Boolean = (mData as? Video)?.findPlaylistId() != null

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
