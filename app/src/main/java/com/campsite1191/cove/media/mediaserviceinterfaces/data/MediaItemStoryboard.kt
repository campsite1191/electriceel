package com.campsite1191.cove.media.mediaserviceinterfaces.data

interface MediaItemStoryboard {
    val groupDurationMS: Int
    val groupSize: Size
    fun getGroupUrl(imgNum: Int): String

    interface Size {
        val durationEachMS: Int
        val startNum: Int
        val width: Int
        val height: Int
        val rowCount: Int
        val colCount: Int
    }
}
