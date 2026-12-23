package com.campsite1191.cove.playback.ui.previewtimebar

import android.graphics.Bitmap
import android.util.Log
import androidx.core.graphics.createBitmap
import coil3.size.Size
import coil3.transform.Transformation
import com.campsite1191.cove.BuildConfig

/**
 * Cuts the frame of the position out of a storyboard sprite sheet.
 */
class StoryboardThumbnailTransformation(
    position: Long,
    private val width: Int,
    private val height: Int,
    private val maxLines: Int,
    private val maxColumns: Int,
    // Duration of each thumbnail in milliseconds
    private val thumbDurationMS: Int
) : Transformation() {
    private companion object {
        private val TAG = StoryboardThumbnailTransformation::class.java.simpleName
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
                    maxColumns,
                    maxLines,
                    thumbPos + 1,
                    y + 1,
                    x + 1
                )
            )
        }
    }

    override val cacheKey: String
        get() = "StoryboardThumbnailTransformation($x,$y)"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = if (this.width == 0) input.width / maxColumns else this.width
        val height = if (this.height == 0) input.height / maxLines else this.height
        return Bitmap.createBitmap(input, x * width, y * height, width, height)
    }

    override fun hashCode(): Int = (x.toString() + y.toString()).hashCode()

    override fun equals(other: Any?): Boolean {
        if (other !is StoryboardThumbnailTransformation) {
            return false
        }
        return other.x == x && other.y == y
    }
}
