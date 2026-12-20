package com.campsite1191.cove.smartyoutubetv2.common.utils

import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.Nullable
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Arrays
import java.util.EnumMap

/**
 * A QR code made on the device (e.g. About, Share link (QR code)): there at once, offline too
 */
class QrCodeEncoder private constructor() {
    companion object {
        /**
         * Modules of white around the code at least, like the codes of api.qrserver.com
         */
        private const val MIN_QUIET_ZONE = 1

        /**
         * Error correction L, like api.qrserver.com: the fewest modules, so the largest ones
         *
         * @return the modules without any white around them, or null if there's no text or it doesn't fit in a QR code
         */
        @Nullable
        @JvmStatic
        fun encode(@Nullable text: String?): BitMatrix? {
            if (text == null || text.isEmpty()) {
                return null
            }

            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java)
            hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.L
            hints[EncodeHintType.MARGIN] = 0

            return try {
                // Zero width and height: a pixel per module
                QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
            } catch (e: WriterException) { // too long
                null
            }
        }

        /**
         * A white square of sizePx with the code in the middle, as large as fits with a whole number of pixels per module:
         * sharp, nothing scaled
         *
         * @return null if there's no text, it doesn't fit in a QR code, or the code doesn't fit in sizePx
         */
        @Nullable
        @JvmStatic
        fun toBitmap(@Nullable text: String?, sizePx: Int): Bitmap? {
            val modules = encode(text) ?: return null

            val moduleCount = modules.width
            val modulePx = sizePx / (moduleCount + MIN_QUIET_ZONE * 2)

            if (modulePx < 1) {
                return null
            }

            val offsetPx = (sizePx - moduleCount * modulePx) / 2
            val pixels = IntArray(sizePx * sizePx)
            Arrays.fill(pixels, Color.WHITE)

            for (y in 0 until moduleCount) {
                for (x in 0 until moduleCount) {
                    if (modules.get(x, y)) {
                        fillModule(pixels, sizePx, offsetPx + x * modulePx, offsetPx + y * modulePx, modulePx)
                    }
                }
            }

            return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
        }

        private fun fillModule(pixels: IntArray, sizePx: Int, left: Int, top: Int, modulePx: Int) {
            for (y in top until top + modulePx) {
                Arrays.fill(pixels, y * sizePx + left, y * sizePx + left + modulePx, Color.BLACK)
            }
        }
    }
}
