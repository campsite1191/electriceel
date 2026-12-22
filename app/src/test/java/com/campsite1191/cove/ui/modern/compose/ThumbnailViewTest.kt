package com.campsite1191.cove.ui.modern.compose

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class ThumbnailViewTest {
    @Test
    fun bucketSize_roundsUpToTheNextWidthBucket() {
        assertArrayEquals(intArrayOf(360, 202), ThumbnailView.bucketSize(264, 148))
        assertArrayEquals(intArrayOf(720, 405), ThumbnailView.bucketSize(528, 297))
        assertArrayEquals(intArrayOf(1080, 607), ThumbnailView.bucketSize(900, 506))
    }

    @Test
    fun bucketSize_keepsWideImagesAtTheirOwnSize() {
        assertArrayEquals(intArrayOf(3000, 1500), ThumbnailView.bucketSize(3000, 1500))
    }

    @Test
    fun bucketSize_handlesUnknownSize() {
        assertArrayEquals(
            intArrayOf(ThumbnailView.SIZE_ORIGINAL, ThumbnailView.SIZE_ORIGINAL),
            ThumbnailView.bucketSize(0, 0),
        )
    }
}
