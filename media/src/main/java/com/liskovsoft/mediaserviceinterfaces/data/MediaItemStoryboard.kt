package com.liskovsoft.mediaserviceinterfaces.data

interface MediaItemStoryboard {
    fun getGroupDurationMS(): Int
    fun getGroupSize(): Size
    fun getGroupUrl(imgNum: Int): String

    interface Size {
        fun getDurationEachMS(): Int
        fun getStartNum(): Int
        fun getWidth(): Int
        fun getHeight(): Int
        fun getRowCount(): Int
        fun getColCount(): Int
    }
}
