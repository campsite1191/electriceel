package com.campsite1191.cove.smartyoutubetv2.sabr.parser.adapter

import android.net.Uri
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.test.utils.FakeExtractorInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.SabrStream
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions.SabrProtocolError
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.misc.SabrExtractorInputTest
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.robolectric.annotation.Config
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31])
class SabrMatroskaAdapterTest {
    private val sabrStream = SabrStream(
        "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
        -1, -1, -1, null, false, "test", 60_000
    )
    private val adapter = SabrMatroskaAdapter(sabrStream)

    @Before
    fun setUp() {
        adapter.init(mock(ExtractorOutput::class.java))
    }

    @Test
    fun reportsABrokenConnection() {
        val error = HttpDataSourceException(
            SocketTimeoutException("timeout"), DATA_SPEC, HttpDataSourceException.TYPE_READ
        )

        assertEquals(Extractor.RESULT_END_OF_INPUT, adapter.read(failingInput(error), PositionHolder()))
        assertSame(error, sabrStream.pollResponseError())
    }

    @Test
    fun doesNotReportACanceledRead() {
        val error = HttpDataSourceException(
            InterruptedIOException("interrupted"), DATA_SPEC, HttpDataSourceException.TYPE_READ
        )

        assertEquals(Extractor.RESULT_END_OF_INPUT, adapter.read(failingInput(error), PositionHolder()))
        assertNull(sabrStream.pollResponseError())
    }

    /**
     * The server refused the request: the load fails with it. Swallowed, the chunk ended as if it had come, and the next one was
     * refused again.
     */
    @Test(expected = SabrProtocolError::class)
    fun propagatesASabrError() {
        adapter.read(
            FakeExtractorInput.Builder().setData(SabrExtractorInputTest.sabrErrorResponse()).build(),
            PositionHolder()
        )
    }

    private fun failingInput(error: IOException): ExtractorInput {
        val input = mock(ExtractorInput::class.java)
        `when`(input.readFully(any(), anyInt(), anyInt(), anyBoolean())).thenThrow(error)
        return input
    }

    private companion object {
        private val DATA_SPEC = DataSpec(Uri.parse("https://rr1---sn-primary.googlevideo.com/videoplayback"))
    }
}
