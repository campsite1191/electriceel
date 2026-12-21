package com.campsite1191.cove.sharedutils

import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.util.Scanner

object TestHelpers {
    @JvmStatic
    @Throws(IOException::class)
    fun isEqual(i1: InputStream, i2: InputStream): Boolean {
        val ch1 = Channels.newChannel(i1)
        val ch2 = Channels.newChannel(i2)

        val buf1 = ByteBuffer.allocateDirect(1024)
        val buf2 = ByteBuffer.allocateDirect(1024)

        try {
            while (true) {
                val n1 = ch1.read(buf1)
                val n2 = ch2.read(buf2)

                if (n1 == -1 || n2 == -1) return n1 == n2

                buf1.flip()
                buf2.flip()

                for (i in 0 until minOf(n1, n2)) {
                    if (buf1.get() != buf2.get()) return false
                }

                buf1.compact()
                buf2.compact()
            }
        } finally {
            i1.close()
            i2.close()
        }
    }

    @JvmStatic
    fun openResource(path: String): InputStream? {
        return TestHelpers::class.java.classLoader?.getResourceAsStream(path)
    }

    @JvmStatic
    fun readResource(path: String): String {
        // A missing resource fails the same way it did in Java: Scanner throws on the null stream.
        return readStream(openResource(path)!!)
    }

    @JvmStatic
    fun readStream(stream: InputStream): String {
        val s = Scanner(stream).useDelimiter("\\A")
        return if (s.hasNext()) s.next() else ""
    }

    /**
     * Unescapes a string that contains standard Java escape sequences.
     *
     * - `\b \f \n \r \t \" \'`: BS, FF, NL, CR, TAB, double and single quote.
     * - `\X \XX \XXX`: octal character specification (0 - 377, 0x00 - 0xFF).
     * - `\\uXXXX`: hexadecimal based Unicode character.
     */
    @JvmStatic
    fun unescapeJavaString(st: String): String {
        val sb = StringBuilder(st.length)
        var i = 0

        while (i < st.length) {
            var ch = st[i]

            if (ch == '\\') {
                val nextChar = if (i == st.length - 1) '\\' else st[i + 1]

                // Octal escape?
                if (nextChar in '0'..'7') {
                    var code = "" + nextChar
                    i++
                    if (i < st.length - 1 && st[i + 1] in '0'..'7') {
                        code += st[i + 1]
                        i++
                        if (i < st.length - 1 && st[i + 1] in '0'..'7') {
                            code += st[i + 1]
                            i++
                        }
                    }
                    sb.append(code.toInt(8).toChar())
                    i++
                    continue
                }

                when (nextChar) {
                    '\\' -> ch = '\\'
                    'b' -> ch = '\b'
                    'f' -> ch = '\u000C'
                    'n' -> ch = '\n'
                    'r' -> ch = '\r'
                    't' -> ch = '\t'
                    '"' -> ch = '"'
                    '\'' -> ch = '\''
                    // Hex Unicode: u????
                    'u' -> {
                        if (i >= st.length - 5) {
                            ch = 'u'
                        } else {
                            val code = Integer.parseInt(
                                "" + st[i + 2] + st[i + 3] + st[i + 4] + st[i + 5], 16
                            )
                            sb.append(Character.toChars(code))
                            i += 5
                            i++
                            continue
                        }
                    }
                }
                i++
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}
