package com.campsite1191.cove.ui.components

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class CardThumbnailTest {
    @Test
    fun bucketSize_roundsUpToTheNextWidthBucket() {
        assertArrayEquals(intArrayOf(360, 202), CardThumbnails.bucketSize(264, 148))
        assertArrayEquals(intArrayOf(720, 405), CardThumbnails.bucketSize(528, 297))
        assertArrayEquals(intArrayOf(1080, 607), CardThumbnails.bucketSize(900, 506))
    }

    @Test
    fun bucketSize_keepsWideImagesAtTheirOwnSize() {
        assertArrayEquals(intArrayOf(3000, 1500), CardThumbnails.bucketSize(3000, 1500))
    }

    @Test
    fun bucketSize_handlesUnknownSize() {
        assertArrayEquals(
            intArrayOf(CardThumbnails.SIZE_ORIGINAL, CardThumbnails.SIZE_ORIGINAL),
            CardThumbnails.bucketSize(0, 0)
        )
    }

    @org.junit.Test
    fun colorCacheStoresAndEvictsByUrl() {
        CardThumbnails.clearColorCache()
        CardThumbnails.cacheSampledColor("https://example.com/a.jpg", 0xFF112233.toInt())
        org.junit.Assert.assertEquals(0xFF112233.toInt(), CardThumbnails.sampledColor("https://example.com/a.jpg"))
        CardThumbnails.clearColorCache()
        org.junit.Assert.assertNull(CardThumbnails.sampledColor("https://example.com/a.jpg"))
    }

}
