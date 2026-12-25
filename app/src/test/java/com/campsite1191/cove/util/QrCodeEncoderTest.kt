package com.campsite1191.cove.util

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.drawable.toBitmap
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.decoder.Decoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QrCodeEncoderTest {
    @Test
    fun codeHasTheText() {
        assertEquals(SHARE_URL, Decoder().decode(QrCodeEncoder.encode(SHARE_URL)).text)
    }

    /**
     * Error correction L, like api.qrserver.com: About's feedback address is version 3 (29 modules), as it was
     * pre-rendered. With M it would be version 4.
     */
    @Test
    fun fewestModules() {
        assertEquals(29, QrCodeEncoder.encode(FEEDBACK_URL)!!.width)
    }

    @Test
    fun bitmapReadsBack() {
        val bitmap = QrCodeEncoder.toBitmap(SHARE_URL, SIZE_PX)

        assertNotNull(bitmap)
        assertEquals(SIZE_PX, bitmap!!.width)
        assertEquals(SIZE_PX, bitmap.height)

        val pixels = IntArray(SIZE_PX * SIZE_PX)
        bitmap.getPixels(pixels, 0, SIZE_PX, 0, 0, SIZE_PX, SIZE_PX)
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(SIZE_PX, SIZE_PX, pixels)))

        assertEquals(SHARE_URL, QRCodeReader().decode(image).text)
    }

    /**
     * 29 modules and 1 of white on each side in 500 pixels: 16 pixels a module, the code 464 pixels, 18 of white before it.
     * The finder pattern in the corner is a dark module, then a white one.
     */
    @Test
    fun modulesAreWholePixelsInTheMiddle() {
        val bitmap = QrCodeEncoder.toBitmap(SHARE_URL, SIZE_PX)

        assertNotNull(bitmap)
        assertEquals(Color.WHITE, bitmap!!.getPixel(17, 17))
        assertEquals(Color.BLACK, bitmap.getPixel(18, 18))
        assertEquals(Color.BLACK, bitmap.getPixel(18 + 15, 18 + 15))
        assertEquals(Color.WHITE, bitmap.getPixel(18 + 16, 18 + 16))
        assertEquals(Color.WHITE, bitmap.getPixel(SIZE_PX - 18, SIZE_PX - 18))
        assertEquals(Color.WHITE, bitmap.getPixel(SIZE_PX - 1, SIZE_PX - 1))
    }

    /**
     * Each code is the same size, whatever the text: it stays in place
     */
    @Test
    fun sameSizeForAnyText() {
        assertEquals(SIZE_PX, QrCodeEncoder.toBitmap("https://youtu.be/dQw4w9WgXcQ?t=0", SIZE_PX)!!.width)
        assertEquals(SIZE_PX, QrCodeEncoder.toBitmap("$FEEDBACK_URL?q=${repeat('a', 200)}", SIZE_PX)!!.width)
    }

    @Test
    fun tooLongForACode() {
        assertNull(QrCodeEncoder.toBitmap(repeat('a', 3000), SIZE_PX))
    }

    /**
     * 31 modules with the white don't fit in 30 pixels
     */
    @Test
    fun tooSmallForTheCode() {
        assertNull(QrCodeEncoder.toBitmap(SHARE_URL, 30))
    }

    @Test
    fun emptyHasNoCode() {
        assertNull(QrCodeEncoder.toBitmap("", SIZE_PX))
    }

    /**
     * E.g. a sign-in error: no address
     */
    @Test
    fun nullHasNoCode() {
        assertNull(QrCodeEncoder.toBitmap(null, SIZE_PX))
    }

    private fun repeat(c: Char, count: Int): String = c.toString().repeat(count)

    companion object {
        private const val SHARE_URL = "https://youtu.be/dQw4w9WgXcQ?t=42"
        private const val FEEDBACK_URL = "https://github.com/cygnusx-1-org/electriceel/issues"
        private const val SIZE_PX = 500
    }
}
