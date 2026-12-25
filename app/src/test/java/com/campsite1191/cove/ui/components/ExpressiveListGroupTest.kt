package com.campsite1191.cove.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpressiveListGroupTest {
    @Test
    fun segmentedCornerRadii_singleOrFocusedUsesFullPill() {
        assertEquals(SegmentRadii(20.dp, 20.dp), segmentedCornerRadii(0, 1, focused = false))
        assertEquals(SegmentRadii(20.dp, 20.dp), segmentedCornerRadii(1, 3, focused = true))
    }

    @Test
    fun segmentedCornerRadii_multiItemGroupRoundsOuterEdges() {
        assertEquals(SegmentRadii(20.dp, 4.dp), segmentedCornerRadii(0, 3, focused = false))
        assertEquals(SegmentRadii(4.dp, 4.dp), segmentedCornerRadii(1, 3, focused = false))
        assertEquals(SegmentRadii(4.dp, 20.dp), segmentedCornerRadii(2, 3, focused = false))
    }

    @Test
    fun partitionSegmentedGroups_splitsAtDividers() {
        val items = listOf("A", "B", "---", "C", "D", "E", "---", "F")
        val positions = partitionSegmentedGroups(items) { it == "---" }

        assertEquals(SegmentedPosition(0, 2), positions[0])
        assertEquals(SegmentedPosition(1, 2), positions[1])
        assertNull(positions[2])
        assertEquals(SegmentedPosition(0, 3), positions[3])
        assertEquals(SegmentedPosition(1, 3), positions[4])
        assertEquals(SegmentedPosition(2, 3), positions[5])
        assertNull(positions[6])
        assertEquals(SegmentedPosition(0, 1), positions[7])
    }

    @Test
    fun partitionSegmentedGroups_handlesEmptyList() {
        assertEquals(emptyList<SegmentedPosition?>(), partitionSegmentedGroups(emptyList<String>()) { false })
    }
}
