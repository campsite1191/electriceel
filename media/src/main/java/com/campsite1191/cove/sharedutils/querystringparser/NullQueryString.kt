package com.campsite1191.cove.sharedutils.querystringparser

import androidx.annotation.NonNull

internal open class NullQueryString private constructor(
    private val mUrl: String?
) : UrlQueryString {
    override fun remove(key: String?) {
    }

    override fun get(key: String?): String? {
        return null
    }

    override fun getFloat(key: String?): Float {
        return 0f
    }

    override fun set(key: String?, value: String?) {
    }

    override fun set(key: String?, value: Int) {
    }

    override fun set(key: String?, value: Float) {
    }

    override fun isEmpty(): Boolean {
        return true
    }

    override fun isValid(): Boolean {
        return false
    }

    @NonNull
    override fun toString(): String {
        return mUrl ?: unsafeNull()
    }

    override fun contains(key: String?): Boolean {
        return false
    }

    companion object {
        @JvmStatic
        fun parse(url: String?): UrlQueryString {
            return NullQueryString(url)
        }

        @Suppress("UNCHECKED_CAST")
        private fun <T> unsafeNull(): T = null as T
    }
}
