package com.campsite1191.cove.sharedutils.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FileHelpersTest {
    @get:Rule
    val mFolder = TemporaryFolder()

    @Test
    fun contentsAsWritten() {
        val file = mFolder.newFile("data")
        val data = StringBuilder()

        // Bigger than any read buffer, with characters of 1 to 4 bytes in UTF-8
        while (data.length < 300_000) {
            data.append("Title • Ünïcödé 日本語 😀&vi;12345&si;")
        }

        FileHelpers.stringToFile(data.toString(), file)

        assertEquals(data.toString(), FileHelpers.getFileContents(file))
    }

    @Test
    fun emptyFile() {
        assertEquals("", FileHelpers.getFileContents(mFolder.newFile("empty")))
    }

    @Test
    fun missingFile() {
        assertNull(FileHelpers.getFileContents(File(mFolder.root, "missing")))
        assertNull(FileHelpers.getFileContents(null))
    }
}
