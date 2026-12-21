package com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter

import com.jayway.jsonpath.ParseContext
import org.apache.commons.io.input.ReaderInputStream
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.lang.reflect.Type

class JsonPathSkipTypeAdapter<T> : JsonPathTypeAdapter<T> {
    constructor(parser: ParseContext, type: Class<*>) : super(parser, type)

    constructor(parser: ParseContext, type: Type) : super(parser, type)

    override fun process(input: InputStream): InputStream = skipFirstLine(input)

    private fun skipFirstLine(input: InputStream): InputStream {
        val reader = BufferedReader(InputStreamReader(input))

        try {
            reader.readLine() // this will read the first line
        } catch (e: IOException) {
            e.printStackTrace()
        }

        return ReaderInputStream(reader, "UTF-8")
    }
}
