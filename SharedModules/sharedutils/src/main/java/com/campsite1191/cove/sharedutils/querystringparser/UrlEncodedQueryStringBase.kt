// Update: https://java.net/projects/urlencodedquerystring/pages/Home

// Copyright (c) 2009, Richard Kennard
// All rights reserved.
//
// Redistribution and use in source and binary forms, with or without
// modification, are permitted provided that the following conditions are met:
// * Redistributions of source code must retain the above copyright
// notice, this list of conditions and the following disclaimer.
// * Redistributions in binary form must reproduce the above copyright
// notice, this list of conditions and the following disclaimer in the
// documentation and/or other materials provided with the distribution.
// * Neither the name of Richard Kennard nor the
// names of its contributors may be used to endorse or promote products
// derived from this software without specific prior written permission.
//
// THIS SOFTWARE IS PROVIDED BY RICHARD KENNARD ''AS IS'' AND ANY
// EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
// WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
// DISCLAIMED. IN NO EVENT SHALL RICHARD KENNARD BE LIABLE FOR ANY
// DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
// (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
// LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
// ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
// (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
// SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.

package com.campsite1191.cove.sharedutils.querystringparser

import java.io.UnsupportedEncodingException
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.ArrayList
import java.util.HashSet
import java.util.LinkedHashMap
import java.util.StringTokenizer

/**
 * Represents a www-form-urlencoded query string containing an (ordered) list of parameters.
 */
internal open class UrlEncodedQueryStringBase private constructor() {

    /**
     * Enumeration of recommended www-form-urlencoded separators.
     */
    enum class Separator(private val mValue: String) {
        /**
         * An ampersand <code>&amp;</code>
         */
        AMPERSAND("&"),

        /**
         * A semicolon <code>;</code>
         */
        SEMICOLON(";");

        /**
         * Returns a String representation of this Separator.
         */
        override fun toString(): String {
            return mValue
        }
    }

    /**
     * Map of query parameters.
     */
    private val queryMap: MutableMap<String, MutableList<String?>> = LinkedHashMap()

    /**
     * Returns the value of the named parameter as a String.
     */
    open fun get(name: String?): String? {
        val parameters = getValues(name)

        if (parameters == null || parameters.isEmpty()) {
            return null
        }

        return parameters[0]
    }

    /**
     * Returns whether the named parameter exists.
     */
    open fun contains(name: String?): Boolean {
        return queryMap.containsKey(name)
    }

    /**
     * Returns an Iterator of String objects containing the names of the parameters.
     */
    open fun getNames(): MutableIterator<String> {
        return queryMap.keys.iterator()
    }

    /**
     * Returns a List of String objects containing all of the values the named parameter has.
     */
    open fun getValues(name: String?): MutableList<String?>? {
        return queryMap[name]
    }

    /**
     * Returns a mutable Map of the query parameters.
     */
    open fun getMap(): MutableMap<String, MutableList<String?>> {
        val map = LinkedHashMap<String, MutableList<String?>>()

        for ((key, listValues) in queryMap.entries) {
            map[key] = ArrayList<String?>(listValues)
        }

        return map
    }

    /**
     * Sets a query parameter.
     */
    open fun set(name: String?, value: String?): UrlEncodedQueryStringBase {
        appendOrSet(name, value, false)
        return this
    }

    /**
     * Sets a query parameter.
     */
    open fun set(name: String?, value: Number?): UrlEncodedQueryStringBase {
        if (value == null) {
            remove(name)
            return this
        }

        appendOrSet(name, value.toString(), false)
        return this
    }

    /**
     * Sets query parameters from a www-form-urlencoded string.
     */
    open fun set(query: String?): UrlEncodedQueryStringBase {
        appendOrSet(query, false)
        return this
    }

    /**
     * Appends a query parameter.
     */
    open fun append(name: String?, value: String?): UrlEncodedQueryStringBase {
        appendOrSet(name, value, true)
        return this
    }

    /**
     * Appends a query parameter.
     */
    open fun append(name: String?, value: Number?): UrlEncodedQueryStringBase {
        if (value == null) {
            throw NullPointerException()
        }

        appendOrSet(name, value.toString(), true)
        return this
    }

    /**
     * Appends query parameters from a www-form-urlencoded string.
     */
    open fun append(query: String?): UrlEncodedQueryStringBase {
        appendOrSet(query, true)
        return this
    }

    /**
     * Returns whether the query string is empty.
     */
    open fun isEmpty(): Boolean {
        return queryMap.isEmpty()
    }

    /**
     * Removes the named query parameter.
     */
    open fun remove(name: String?): UrlEncodedQueryStringBase {
        appendOrSet(name, null, false)
        return this
    }

    /**
     * Applies the query string to the given URI.
     */
    open fun apply(uri: URI?): URI {
        return apply(uri, Separator.AMPERSAND)
    }

    /**
     * Applies the query string to the given URI, using the given separator between parameters.
     */
    open fun apply(uri: URI?, separator: Separator?): URI {
        if (uri == null) {
            throw NullPointerException()
        }

        // Note this code is essentially a copy of 'java.net.URI.defineString',
        // which is private. We cannot use the 'new URI( scheme, userInfo, ... )' or
        // 'new URI( scheme, authority, ... )' constructors because they double
        // encode the query string using 'java.net.URI.quote'

        val builder = StringBuilder()
        if (uri.scheme != null) {
            builder.append(uri.scheme)
            builder.append(':')
        }
        if (uri.host != null) {
            builder.append("//")
            if (uri.userInfo != null) {
                builder.append(uri.userInfo)
                builder.append('@')
            }
            builder.append(uri.host)
            if (uri.port != -1) {
                builder.append(':')
                builder.append(uri.port)
            }
        } else if (uri.authority != null) {
            builder.append("//")
            builder.append(uri.authority)
        }
        if (uri.path != null) {
            builder.append(uri.path)
        }

        val query = toString(separator)
        if (query.isNotEmpty()) {
            builder.append('?')
            builder.append(query)
        }
        if (uri.fragment != null) {
            builder.append('#')
            builder.append(uri.fragment)
        }

        try {
            return URI(builder.toString())
        } catch (e: URISyntaxException) {
            // Can never happen, as the given URI will always be valid,
            // and getQuery() will always return a valid query string

            throw RuntimeException(e)
        }
    }

    /**
     * Compares the specified object with this UrlEncodedQueryString for equality.
     */
    override fun equals(other: Any?): Boolean {
        if (other === this) {
            return true
        }

        if (other !is UrlEncodedQueryStringBase) {
            return false
        }

        val query = toString()
        val thatQuery = other.toString()

        return query == thatQuery
    }

    /**
     * Returns a hash code value for the UrlEncodedQueryString.
     */
    override fun hashCode(): Int {
        return toString().hashCode()
    }

    /**
     * Returns a www-form-urlencoded string of the query parameters.
     */
    override fun toString(): String {
        return toString(Separator.AMPERSAND)
    }

    /**
     * Returns a www-form-urlencoded string of the query parameters, using the given
     * separator between parameters.
     */
    open fun toString(separator: Separator?): String {
        val builder = StringBuilder()

        for (name in queryMap.keys) {
            val values = queryMap[name]
            if (values != null) {
                for (value in values) {
                    if (builder.isNotEmpty()) {
                        if (separator == null) {
                            throw NullPointerException()
                        }
                        builder.append(separator.toString())
                    }

                    // Encode names and values. Do this in toString(), rather than
                    // append/set, so that the Map always contains the
                    // raw, unencoded values

                    try {
                        builder.append(URLEncoder.encode(name, "UTF-8"))

                        if (value != null) {
                            builder.append('=')
                            builder.append(URLEncoder.encode(value, "UTF-8"))
                        }
                    } catch (e: UnsupportedEncodingException) {
                        // Should never happen. UTF-8 should always be available
                        // according to Java spec

                        throw RuntimeException(e)
                    }
                }
            }
        }

        return builder.toString()
    }

    /**
     * Helper method for append and set
     */
    private fun appendOrSet(name: String?, value: String?, append: Boolean) {
        if (name == null) {
            throw NullPointerException("name")
        }

        // If we're appending, and there's an existing parameter...

        if (append) {
            val listValues = queryMap[name]

            // ...add to it

            if (listValues != null) {
                listValues.add(value)
                return
            }
        }

        // ...otherwise, if we're setting and the value is null...

        else if (value == null) {
            // ...remove it

            queryMap.remove(name)
            return
        }

        // ...otherwise, create a new one

        val listValues = ArrayList<String?>()
        listValues.add(value)

        queryMap[name] = listValues
    }

    /**
     * Helper method for append and set
     */
    private fun appendOrSet(parameters: CharSequence?, append: Boolean) {
        // Nothing to do?

        if (parameters == null) {
            return
        }

        // Note we always parse using PARSE_PARAMETER_SEPARATORS, regardless
        // of what the user later nominates as their output parameter
        // separator using toString()

        val tokenizer = StringTokenizer(parameters.toString(), PARSE_PARAMETER_SEPARATORS)

        var setAlreadyParsed: MutableSet<String>? = null

        while (tokenizer.hasMoreTokens()) {
            val parameter = tokenizer.nextToken()

            val indexOf = parameter.indexOf('=')

            try {
                var name: String
                var value: String?

                if (indexOf == -1) {
                    name = parameter
                    value = null
                } else {
                    name = parameter.substring(0, indexOf)
                    value = parameter.substring(indexOf + 1)
                }

                // Decode the name if necessary (i.e. %70age=1 becomes page=1)

                name = URLDecoder.decode(name, "UTF-8")

                // When not appending, the first time we see a given
                // name it is important to remove it from the existing
                // parameters

                if (!append) {
                    val parsed = setAlreadyParsed ?: HashSet<String>()
                    setAlreadyParsed = parsed

                    if (!parsed.contains(name)) {
                        remove(name)
                    }

                    parsed.add(name)
                }

                if (value != null) {
                    value = URLDecoder.decode(value, "UTF-8")
                }

                appendOrSet(name, value, true)
            } catch (e: UnsupportedEncodingException) {
                // Should never happen. UTF-8 should always be available
                // according to Java spec

                throw RuntimeException(e)
            }
        }
    }

    companion object {
        /**
         * Separators to honour when parsing query strings.
         */
        private val PARSE_PARAMETER_SEPARATORS: String =
            Separator.AMPERSAND.toString() + Separator.SEMICOLON.toString()

        /**
         * Creates an empty UrlEncodedQueryString.
         */
        @JvmStatic
        fun create(): UrlEncodedQueryStringBase {
            return UrlEncodedQueryStringBase()
        }

        /**
         * Creates a UrlEncodedQueryString from the given Map.
         */
        @JvmStatic
        fun create(parameterMap: MutableMap<String, MutableList<String?>>?): UrlEncodedQueryStringBase {
            val queryString = UrlEncodedQueryStringBase()

            if (parameterMap == null) {
                throw NullPointerException()
            }

            // Defensively copy the List<String>'s

            for ((key, value) in parameterMap.entries) {
                queryString.queryMap[key] = ArrayList<String?>(value)
            }

            return queryString
        }

        /**
         * Creates a UrlEncodedQueryString by parsing the given query string.
         */
        @JvmStatic
        fun parse(query: CharSequence?): UrlEncodedQueryStringBase {
            val queryString = UrlEncodedQueryStringBase()

            // Note: import to call appendOrSet with 'true', in
            // case the given query contains multi-valued parameters

            queryString.appendOrSet(query, true)

            return queryString
        }

        /**
         * Creates a UrlEncodedQueryString by extracting and parsing the query component from the given
         * URI.
         */
        @JvmStatic
        fun parse(uri: URI?): UrlEncodedQueryStringBase {
            // Note: use uri.getRawQuery, not uri.getQuery, in case the
            // query parameters contain encoded ampersands (%26)

            if (uri == null) {
                throw NullPointerException()
            }

            return parse(uri.rawQuery)
        }
    }
}
