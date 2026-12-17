package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import com.bumptech.glide.request.target.Target
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class ModernThumbnailViewTest {
    @Test
    fun bucketSize_roundsUpToTheNextWidthBucket() {
        assertArrayEquals(intArrayOf(360, 202), ModernThumbnailView.bucketSize(264, 148))
        assertArrayEquals(intArrayOf(720, 405), ModernThumbnailView.bucketSize(528, 297))
        assertArrayEquals(intArrayOf(1080, 607), ModernThumbnailView.bucketSize(900, 506))
    }

    @Test
    fun bucketSize_keepsWideImagesAtTheirOwnSize() {
        assertArrayEquals(intArrayOf(3000, 1500), ModernThumbnailView.bucketSize(3000, 1500))
    }

    @Test
    fun bucketSize_handlesUnknownSize() {
        assertArrayEquals(
            intArrayOf(Target.SIZE_ORIGINAL, Target.SIZE_ORIGINAL),
            ModernThumbnailView.bucketSize(0, 0),
        )
    }
}
