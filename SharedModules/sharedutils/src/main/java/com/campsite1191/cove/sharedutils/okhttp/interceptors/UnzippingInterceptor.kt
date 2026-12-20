package com.campsite1191.cove.sharedutils.okhttp.interceptors

import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.internal.http.RealResponseBody
import okio.GzipSource
import okio.InflaterSource
import okio.buffer
import okio.source
import org.brotli.dec.BrotliInputStream
import java.io.IOException
import java.util.zip.Inflater

open class UnzippingInterceptor : Interceptor {
    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val response: Response = try {
            chain.proceed(chain.request())
        } catch (e: NullPointerException) { // proxy error?
            createEmptyResponse(chain)
        }

        return unzip(response) ?: response
    }

    // copied from okhttp3.internal.http.HttpEngine (because is private)
    @Throws(IOException::class)
    private fun unzip(response: Response?): Response? {
        val body: ResponseBody? = response?.body
        if (response == null || body == null) {
            return response
        }

        //check if we have gzip response
        val contentEncoding = response.headers["Content-Encoding"]

        //this is used to decompress gzipped responses
        if (contentEncoding != null && contentEncoding == "gzip") {
            val contentLength = -1L
            val responseBody = GzipSource(body.source())
            val strippedHeaders = stripHeaders(response.headers)
            return response.newBuilder().headers(strippedHeaders).body(
                RealResponseBody(toString(body.contentType()), contentLength, responseBody.buffer())
            ).build()
        } else if (contentEncoding != null && contentEncoding == "deflate") {
            val contentLength = -1L
            val responseBody = InflaterSource(body.source(), Inflater(true))
            val strippedHeaders = stripHeaders(response.headers)
            return response.newBuilder().headers(strippedHeaders).body(
                RealResponseBody(toString(body.contentType()), contentLength, responseBody.buffer())
            ).build()
        } else if (contentEncoding != null && contentEncoding == "br") {
            val contentLength = -1L
            val responseBody = BrotliInputStream(body.byteStream()).source()
            val strippedHeaders = stripHeaders(response.headers)
            return response.newBuilder().headers(strippedHeaders).body(
                RealResponseBody(toString(body.contentType()), contentLength, responseBody.buffer())
            ).build()
        } else {
            return response
        }
    }

    private fun createEmptyResponse(chain: Interceptor.Chain): Response {
        val builder = Response.Builder()
        builder.request(chain.request())
        builder.protocol(Protocol.HTTP_1_1)
        builder.code(204)
        builder.message("Empty response")
        builder.body("".toResponseBody("text/plain; charset=UTF-8".toMediaType()))

        return builder.build()
    }

    companion object {
        @JvmStatic
        private fun toString(mediaType: MediaType?): String? {
            return mediaType?.toString()
        }

        @JvmStatic
        private fun stripHeaders(headers: Headers): Headers {
            return headers.newBuilder()
                .removeAll("Content-Encoding")
                .removeAll("Content-Length")
                .build()
        }
    }
}
