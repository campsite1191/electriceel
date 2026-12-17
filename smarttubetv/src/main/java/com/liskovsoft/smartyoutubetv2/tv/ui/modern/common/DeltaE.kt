package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import androidx.core.graphics.ColorUtils
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How different two colors look: CIEDE2000 in CIELAB.
 */
object DeltaE {
    private val POW_25_7 = 25.0.pow(7)

    @JvmStatic
    fun between(color1: Int, color2: Int): Double = cie2000(lab(color1), lab(color2))

    private fun lab(color: Int): DoubleArray {
        val lab = DoubleArray(3)
        ColorUtils.RGBToLAB((color shr 16) and 0xFF, (color shr 8) and 0xFF, color and 0xFF, lab)
        return lab
    }

    @JvmStatic
    fun cie2000(lab1: DoubleArray, lab2: DoubleArray): Double {
        val l1 = lab1[0]
        val a1 = lab1[1]
        val b1 = lab1[2]
        val l2 = lab2[0]
        val a2 = lab2[1]
        val b2 = lab2[2]

        val cBar7 = ((hypot(a1, b1) + hypot(a2, b2)) / 2).pow(7)
        val g = 0.5 * (1 - sqrt(cBar7 / (cBar7 + POW_25_7)))
        val a1p = a1 * (1 + g)
        val a2p = a2 * (1 + g)
        val c1p = hypot(a1p, b1)
        val c2p = hypot(a2p, b2)
        val h1p = hue(a1p, b1)
        val h2p = hue(a2p, b2)
        val achromatic = c1p * c2p == 0.0

        val dLp = l2 - l1
        val dCp = c2p - c1p
        var dhp = 0.0

        if (!achromatic) {
            dhp = h2p - h1p
            if (dhp > 180) {
                dhp -= 360
            } else if (dhp < -180) {
                dhp += 360
            }
        }

        val dHp = 2 * sqrt(c1p * c2p) * sin(Math.toRadians(dhp / 2))

        val lBarP = (l1 + l2) / 2
        val cBarP = (c1p + c2p) / 2
        val hBarP = when {
            achromatic -> h1p + h2p
            abs(h1p - h2p) <= 180 -> (h1p + h2p) / 2
            h1p + h2p < 360 -> (h1p + h2p + 360) / 2
            else -> (h1p + h2p - 360) / 2
        }

        val t = 1 - 0.17 * cosDeg(hBarP - 30) + 0.24 * cosDeg(2 * hBarP) +
            0.32 * cosDeg(3 * hBarP + 6) - 0.20 * cosDeg(4 * hBarP - 63)
        val dTheta = 30 * exp(-((hBarP - 275) / 25).pow(2))
        val cBarP7 = cBarP.pow(7)
        val rc = 2 * sqrt(cBarP7 / (cBarP7 + POW_25_7))
        val lBarP50 = (lBarP - 50) * (lBarP - 50)
        val sl = 1 + 0.015 * lBarP50 / sqrt(20 + lBarP50)
        val sc = 1 + 0.045 * cBarP
        val sh = 1 + 0.015 * cBarP * t
        val rt = -sin(Math.toRadians(2 * dTheta)) * rc

        val dl = dLp / sl
        val dc = dCp / sc
        val dh = dHp / sh
        return sqrt(dl * dl + dc * dc + dh * dh + rt * dc * dh)
    }

    private fun hue(a: Double, b: Double): Double {
        if (a == 0.0 && b == 0.0) {
            return 0.0
        }
        val degrees = Math.toDegrees(atan2(b, a))
        return if (degrees < 0) degrees + 360 else degrees
    }

    private fun cosDeg(degrees: Double): Double = cos(Math.toRadians(degrees))
}
