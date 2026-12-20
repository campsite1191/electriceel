package com.campsite1191.cove.sharedutils.querystringparser

import android.net.Uri
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.io.InputStream

open class UrlQueryStringFactory {
    companion object {
        @JvmStatic
        fun parse(url: Uri?): UrlQueryString {
            if (url == null) {
                return unsafeNull()
            }

            return parse(url.toString())
        }

        @JvmStatic
        fun parse(urlContent: InputStream?): UrlQueryString {
            return parse(Helpers.toString(urlContent))
        }

        //public static UrlQueryString parse(String url) {
        //    UrlQueryString pathQueryString = PathQueryString.parse(url);
        //
        //    if (pathQueryString.isValid()) {
        //        return pathQueryString;
        //    }
        //
        //    UrlQueryString urlQueryString = UrlEncodedQueryString.parse(url);
        //
        //    if (urlQueryString.isValid()) {
        //        return urlQueryString;
        //    }
        //
        //    return NullQueryString.parse(url);
        //}

        @JvmStatic
        fun parse(url: String?): UrlQueryString {
            return CombinedQueryString.parse(url)
        }

        @Suppress("UNCHECKED_CAST")
        private fun <T> unsafeNull(): T = null as T
    }
}
