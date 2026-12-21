package com.campsite1191.cove.mediaserviceinterfaces.data

interface PlaylistInfo {
    val title: String?
    val playlistId: String?
    val isSelected: Boolean
    val size: Int
    val currentIndex: Int
}
