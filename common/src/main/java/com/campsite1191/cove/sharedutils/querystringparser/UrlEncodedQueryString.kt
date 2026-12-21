package com.campsite1191.cove.sharedutils.querystringparser

import androidx.annotation.NonNull
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.net.URI
import java.net.URISyntaxException
import java.util.regex.Pattern

open class UrlEncodedQueryString private constructor(url: String?) : UrlQueryString {
    private var mQueryPrefix: String? = null
    private var mQueryString: UrlEncodedQueryStringBase? = null
    private var mUrl: String? = null

    init {
        if (url != null) {
            mUrl = url

            if (Helpers.isValidUrl(url)) {
                val parsedUrl = getURI(url)
                if (parsedUrl != null) {
                    mQueryPrefix = String.format("%s://%s%s", parsedUrl.scheme, parsedUrl.host, parsedUrl.path)
                    mQueryString = UrlEncodedQueryStringBase.parse(parsedUrl)
                }
            } else { // Only query
                mQueryString = UrlEncodedQueryStringBase.parse(url)
            }
        }
    }

    private fun getURI(url: String?): URI? {
        if (url == null) {
            return null
        }

        try {
            // Fix illegal character exception. E.g.
            // https://www.youtube.com/results?search_query=Джентльмены удачи
            // https://www.youtube.com/results?search_query=|FR|+Mrs.+Doubtfire
            // https://youtu.be/wTw-jreMgCk\ (last char isn't valid)
            // https://m.youtube.com/watch?v=JsY3_Va6uqI&feature=emb_title###&Urj7svfj=&Rkj2f3jk=&Czj1i9k6= (# isn't valid)
            return URI(
                if (url.length > 100) // OOM fix: don't replace long string
                    url
                else url
                    .replace(" ", "+")
                    .replace("|", "%7C")
                    .replace("\\", "/")
                    .replace("#", "")
            )
        } catch (e: URISyntaxException) {
            //throw new RuntimeException(e);
        }

        return null
    }

    override fun remove(key: String?) {
        mQueryString?.remove(key)
    }

    override fun get(key: String?): String? {
        return mQueryString?.get(key)
    }

    override fun getFloat(key: String?): Float {
        val value = get(key)
        return if (value != null) value.toFloat() else 0f
    }

    override fun set(key: String?, value: String?) {
        mQueryString?.set(key, value)
    }

    override fun set(key: String?, value: Float) {
        set(key, java.lang.String.valueOf(value))
    }

    override fun set(key: String?, value: Int) {
        set(key, java.lang.String.valueOf(value))
    }

    @NonNull
    override fun toString(): String {
        val queryString = mQueryString ?: return mUrl ?: ""

        return if (mQueryPrefix != null)
            String.format("%s?%s", mQueryPrefix, queryString)
        else
            queryString.toString()
    }

    /**
     * Check query string
     */
    override fun isValid(): Boolean {
        val url = mUrl ?: return false

        return Helpers.matchAll(url, VALIDATION_PATTERN)
    }

    override fun isEmpty(): Boolean {
        return mUrl.isNullOrEmpty()
    }

    override fun contains(key: String?): Boolean {
        return mQueryString?.contains(key) == true
    }

    companion object {
        private val VALIDATION_PATTERN = Pattern.compile("[^\\/?&]+=[^\\/&]+")

        @JvmStatic
        fun parse(url: String?): UrlEncodedQueryString {
            return UrlEncodedQueryString(url)
        }
    }
}
