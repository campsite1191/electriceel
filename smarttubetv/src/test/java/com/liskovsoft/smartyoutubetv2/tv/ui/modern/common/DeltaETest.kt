package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import org.junit.Assert.assertEquals
import org.junit.Test

class DeltaETest {
    /**
     * Pairs of the formula's test data (Sharma, Wu and Dalal 2005, table 1): {L1, a1, b1, L2, a2, b2, ΔE00}
     */
    private val sharma = arrayOf(
        doubleArrayOf(50.0, 2.6772, -79.7751, 50.0, 0.0, -82.7485, 2.0425),
        doubleArrayOf(50.0, 3.1571, -77.2803, 50.0, 0.0, -82.7485, 2.8615),
        doubleArrayOf(50.0, 2.8361, -74.0200, 50.0, 0.0, -82.7485, 3.4412),
        doubleArrayOf(50.0, 0.0, 0.0, 50.0, -1.0, 2.0, 2.3669),
        doubleArrayOf(50.0, 2.49, -0.001, 50.0, -2.49, 0.0009, 7.1792),
        doubleArrayOf(50.0, 2.5, 0.0, 73.0, 25.0, -18.0, 27.1492),
    )

    @Test
    fun matchesThePublishedTestData() {
        for (pair in sharma) {
            val lab1 = doubleArrayOf(pair[0], pair[1], pair[2])
            val lab2 = doubleArrayOf(pair[3], pair[4], pair[5])
            assertEquals(pair[6], DeltaE.cie2000(lab1, lab2), 0.0001)
            assertEquals(pair[6], DeltaE.cie2000(lab2, lab1), 0.0001)
        }
    }

    @Test
    fun aColorIsItself() {
        assertEquals(0.0, DeltaE.between(0xFFFF0033.toInt(), 0xFFFF0033.toInt()), 0.0)
        assertEquals(0.0, DeltaE.between(0xFF808080.toInt(), 0xFF808080.toInt()), 0.0)
    }
}
