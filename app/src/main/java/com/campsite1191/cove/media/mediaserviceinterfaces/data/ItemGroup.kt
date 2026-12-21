package com.campsite1191.cove.media.mediaserviceinterfaces.data

interface ItemGroup {
    val id: String
    val title: String
    val iconUrl: String?
    val items: List<Item>
    val badge: String?
    fun findItem(channelOrVideoId: String): Item?
    fun add(mediaItem: Item)
    fun addAll(newMediaItems: List<Item>)
    fun remove(channelOrVideoId: String)
    fun contains(channelOrVideoId: String?): Boolean
    fun isEmpty(): Boolean

    interface Item {
        val title: String?
        val subtitle: CharSequence?
        val iconUrl: String?
        val channelId: String?
        val videoId: String?
        val badge: String?
        val likeCount: Int
    }
}
