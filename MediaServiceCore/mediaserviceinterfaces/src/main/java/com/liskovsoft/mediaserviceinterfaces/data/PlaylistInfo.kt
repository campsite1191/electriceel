package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface PlaylistInfo {
    val title: String?
    val playlistId: String?
    val isSelected: Boolean
    val size: Int
    val currentIndex: Int
}
