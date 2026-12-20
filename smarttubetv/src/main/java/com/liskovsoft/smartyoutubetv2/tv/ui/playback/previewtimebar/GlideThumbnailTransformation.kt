package com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar

import android.graphics.Bitmap
import android.util.Log
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import com.liskovsoft.smartyoutubetv2.common.BuildConfig
import java.nio.ByteBuffer
import java.security.MessageDigest

class GlideThumbnailTransformation(
    position: Long,
    private val width: Int,
    private val height: Int,
    private val maxLines: Int,
    private val maxColumns: Int,
    private val thumbDurationMS: Int // duration of each thumbnail in milliseconds
) : BitmapTransformation() {
    private companion object {
        private val TAG = GlideThumbnailTransformation::class.java.simpleName
    }

    private val x: Int
    private val y: Int

    constructor(position: Long) : this(position, 0, 0, 7, 7, 5000)

    init {
        val thumbPos = position.toInt() / thumbDurationMS
        y = thumbPos / maxLines
        x = thumbPos % maxColumns

        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                String.format(
                    "Thumbnail coordinates (%sx%s): pos: %s, line: %s, col: %s",
                    maxColumns, maxLines, thumbPos + 1, y + 1, x + 1
                )
            )
        }
    }

    override fun transform(pool: BitmapPool, groupBitmap: Bitmap, outWidth: Int, outHeight: Int): Bitmap {
        val width = if (this.width == 0) groupBitmap.width / maxColumns else this.width
        val height = if (this.height == 0) groupBitmap.height / maxLines else this.height
        return Bitmap.createBitmap(groupBitmap, x * width, y * height, width, height)
    }

    override fun updateDiskCacheKey(messageDigest: MessageDigest) {
        val data = ByteBuffer.allocate(8).putInt(x).putInt(y).array()
        messageDigest.update(data)
    }

    override fun hashCode(): Int {
        return (x.toString() + y.toString()).hashCode()
    }

    override fun equals(other: Any?): Boolean {
        if (other !is GlideThumbnailTransformation) {
            return false
        }
        return other.x == x && other.y == y
    }
}
