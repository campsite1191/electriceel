package com.liskovsoft.mediaserviceinterfaces.data

interface ItemGroup {
    fun getId(): String
    fun getTitle(): String
    fun getIconUrl(): String?
    fun getItems(): List<Item>
    fun getBadge(): String?
    fun findItem(channelOrVideoId: String): Item?
    fun add(mediaItem: Item)
    fun addAll(newMediaItems: List<Item>)
    fun remove(channelOrVideoId: String)
    fun contains(channelOrVideoId: String?): Boolean
    fun isEmpty(): Boolean

    interface Item {
        fun getTitle(): String?
        fun getSubtitle(): CharSequence?
        fun getIconUrl(): String?
        fun getChannelId(): String?
        fun getVideoId(): String?
        fun getBadge(): String?
        fun getLikeCount(): Int
    }
}
