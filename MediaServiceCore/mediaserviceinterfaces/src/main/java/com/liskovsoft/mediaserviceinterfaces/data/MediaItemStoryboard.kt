package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface MediaItemStoryboard {
    val groupDurationMS: Int
    val groupSize: Size
    fun getGroupUrl(imgNum: Int): String?

    @JvmSuppressWildcards
    interface Size {
        val durationEachMS: Int
        val startNum: Int
        val width: Int
        val height: Int
        val rowCount: Int
        val colCount: Int
    }
}
