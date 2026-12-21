package com.campsite1191.cove.sharedutils.configparser

import com.campsite1191.cove.sharedutils.TestHelpers
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AssetPropertyParserTest {
    private lateinit var mParser: AssetPropertyParser2

    @Before
    fun setUp() {
        mParser = AssetPropertyParser2(RuntimeEnvironment.getApplication(), TestHelpers.openResource("test.properties"))
    }

    @Test
    fun testGetKeyValue() {
        assertEquals("simple_value", mParser.get("simple_key"))
    }

    @Test
    fun testGetArray() {
        assertEquals(5, mParser.getArray("simple_array_key")?.size)
    }

    @Test
    fun getGetValueWithoutComment() {
        assertEquals("simple_value2", mParser.get("simple_key2"))
    }
}
