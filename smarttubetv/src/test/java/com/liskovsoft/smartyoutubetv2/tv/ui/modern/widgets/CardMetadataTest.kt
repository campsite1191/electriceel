package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardMetadataTest {
    @Test
    fun authorViewsAge_splitsIntoTwoLines() {
        val meta = CardMetadata.parse("BERRY • 80K views • 2 years ago")

        assertNull(meta.label)
        assertEquals("BERRY", meta.line1)
        assertEquals("80K views • 2 years ago", meta.line2)
    }

    @Test
    fun leadingLabel_isExtractedAsBadge() {
        val meta = CardMetadata.parse("4K • Epico! • 76K views • 1 day ago")

        assertEquals("4K", meta.label)
        assertEquals("Epico!", meta.line1)
        assertEquals("76K views • 1 day ago", meta.line2)
    }

    @Test
    fun singlePart_isAuthorOnly() {
        val meta = CardMetadata.parse("Tintoria Podcast")

        assertEquals("Tintoria Podcast", meta.line1)
        assertNull(meta.line2)
    }

    @Test
    fun viewsOnly_goesToSecondLine() {
        val meta = CardMetadata.parse("1.4M views • 5 days ago")

        assertNull(meta.line1)
        assertEquals("1.4M views • 5 days ago", meta.line2)
    }

    @Test
    fun liveMark_isRemoved() {
        val meta = CardMetadata.parse("Sky TG24 • 3K watching • LIVE")

        assertEquals("Sky TG24", meta.line1)
        assertEquals("3K watching", meta.line2)
    }

    @Test
    fun empty_returnsNoLines() {
        val meta = CardMetadata.parse(null)

        assertNull(meta.line1)
        assertNull(meta.line2)
        assertNull(meta.label)
    }
}
