package com.campsite1191.cove.smartyoutubetv2.sabr.parser.ump

import org.junit.Assert.assertEquals
import org.junit.Test

class UMPPartIdTest {
    /**
     * Every id the object defines is named as its constant: a new one added without a name in nameOf fails here.
     */
    @Test
    fun everyPartIdIsNamed() {
        for (field in UMPPartId::class.java.declaredFields) {
            // The Compose compiler (applied to the whole app module) adds a synthetic $stable
            if (field.type != Int::class.java || field.name.startsWith("$")) {
                continue
            }

            assertEquals(field.name, UMPPartId.nameOf(field.getInt(null)))
        }
    }

    @Test
    fun anUnknownIdSaysSo() {
        assertEquals("UNKNOWN(999)", UMPPartId.nameOf(999))
    }
}
