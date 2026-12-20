package com.liskovsoft.mediaserviceinterfaces.data

interface PlaylistInfo {
    fun getTitle(): String?
    fun getPlaylistId(): String?
    fun isSelected(): Boolean
    fun getSize(): Int
    fun getCurrentIndex(): Int
}
