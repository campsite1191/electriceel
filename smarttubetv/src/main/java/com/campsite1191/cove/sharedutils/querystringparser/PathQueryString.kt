package com.campsite1191.cove.sharedutils.querystringparser

import androidx.annotation.NonNull
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.util.regex.Pattern

/**
 * Example: http://myurl.com/key1/value1/key2/value2/key3/value3<br></br>
 * Should contain at least one key/value pair: http://myurl.com/key/value/<br></br>
 * Regex: \/key\/([^\/]*)
 */
internal open class PathQueryString(url: String?) : UrlQueryString {
    private var mUrl: String? = Helpers.replace(url, ENDING_PATTERN, "")

    override fun get(key: String?): String? {
        val url = mUrl ?: return null

        val template = "\\/%s\\/([^\\/]*)"
        val pattern = Pattern.compile(String.format(template, key))
        val matcher = pattern.matcher(url)
        val result = matcher.find()
        return if (result) matcher.group(1) else null
    }

    override fun getFloat(key: String?): Float {
        val value = get(key)
        return if (value != null) value.toFloat() else 0f
    }

    override fun set(key: String?, value: String?) {
        val url = mUrl ?: return

        if (value == null) {
            return
        }

        if (!replace(key, value)) {
            val pattern = if (url.endsWith("/")) "%s/%s" else "/%s/%s"
            mUrl = url + String.format(pattern, key, value)
        }
    }

    override fun set(key: String?, value: Float) {
        set(key, java.lang.String.valueOf(value))
    }

    override fun set(key: String?, value: Int) {
        set(key, java.lang.String.valueOf(value))
    }

    private fun replace(key: String?, newValue: String?): Boolean {
        val url = mUrl ?: return false

        val template = "\\/%s\\/[^\\/]*"
        val updatedUrl = Pattern.compile(String.format(template, key))
            .matcher(url)
            .replaceAll(String.format("\\/%s\\/%s", key, newValue))
        mUrl = updatedUrl

        return updatedUrl != url
    }

    override fun remove(key: String?) {
        val url = mUrl ?: return

        val template = "\\/%s\\/[^\\/]*"
        mUrl = Pattern.compile(String.format(template, key)).matcher(url).replaceAll("")
    }

    @NonNull
    override fun toString(): String {
        return mUrl ?: unsafeNull()
    }

    override fun isEmpty(): Boolean {
        return mUrl.isNullOrEmpty()
    }

    override fun isValid(): Boolean {
        val url = mUrl ?: return false

        return Helpers.matchAll(url, VALIDATION_PATTERN)
    }

    override fun contains(key: String?): Boolean {
        return get(key) != null
    }

    companion object {
        private val VALIDATION_PATTERN = Pattern.compile("\\/[^\\/]+\\/[^\\/]+\\/[^\\/]+")
        private val ENDING_PATTERN = Pattern.compile("\\?.*")

        @JvmStatic
        fun parse(url: String?): PathQueryString {
            return PathQueryString(url)
        }

        @Suppress("UNCHECKED_CAST")
        private fun <T> unsafeNull(): T = null as T
    }
}
