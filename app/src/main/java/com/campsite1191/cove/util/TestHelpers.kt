package com.campsite1191.cove.util

import java.io.IOException
import java.io.InputStream

internal object TestHelpers {
    @Throws(IOException::class)
    fun openResource(path: String): InputStream? = TestHelpers::class.java.classLoader?.getResourceAsStream(path)

    fun readResource(path: String): String {
        // A missing resource fails the same way it did in Java: there is no stream to read
        val stream = openResource(path) ?: throw NullPointerException("Missing resource: $path")
        return stream.bufferedReader().use { it.readText() }
    }
}
