package com.campsite1191.cove.sharedutils.querystringparser

import androidx.annotation.NonNull

internal open class CombinedQueryString(url: String?) : UrlQueryString {
    private val mQueryStrings: MutableList<UrlQueryString> = ArrayList()

    init {
        val urlQueryString = UrlEncodedQueryString.parse(url)

        if (urlQueryString.isValid()) {
            mQueryStrings.add(urlQueryString)
        }

        val pathQueryString = PathQueryString.parse(url)

        if (pathQueryString.isValid()) {
            mQueryStrings.add(pathQueryString)
        }

        if (mQueryStrings.isEmpty()) {
            mQueryStrings.add(NullQueryString.parse(url))
        }
    }

    override fun remove(key: String?) {
        for (queryString in mQueryStrings) {
            queryString.remove(key)
        }
    }

    override fun get(key: String?): String? {
        for (queryString in mQueryStrings) {
            val value = queryString.get(key)
            if (value != null) {
                return value
            }
        }

        return null
    }

    override fun getFloat(key: String?): Float {
        for (queryString in mQueryStrings) {
            val value = queryString.getFloat(key)
            if (value != 0f) {
                return value
            }
        }

        return 0f
    }

    override fun set(key: String?, value: String?) {
        for (queryString in mQueryStrings) {
            queryString.set(key, value)
        }
    }

    override fun set(key: String?, value: Int) {
        for (queryString in mQueryStrings) {
            queryString.set(key, value)
        }
    }

    override fun set(key: String?, value: Float) {
        for (queryString in mQueryStrings) {
            queryString.set(key, value)
        }
    }

    override fun isEmpty(): Boolean {
        for (queryString in mQueryStrings) {
            return queryString.isEmpty()
        }

        return true
    }

    override fun isValid(): Boolean {
        for (queryString in mQueryStrings) {
            return queryString.isValid()
        }

        return false
    }

    override fun contains(key: String?): Boolean {
        for (queryString in mQueryStrings) {
            val contains = queryString.contains(key)
            if (contains) {
                return true
            }
        }

        return false
    }

    @NonNull
    override fun toString(): String {
        for (queryString in mQueryStrings) {
            return queryString.toString()
        }

        return super.toString()
    }

    companion object {
        @JvmStatic
        fun parse(url: String?): UrlQueryString {
            return CombinedQueryString(url)
        }
    }
}
