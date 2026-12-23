package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import android.net.Uri
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val PARAM_URL = "url"
private const val PARAM_S = "s"
private const val PARAM_CIPHER = "cipher"
private const val PARAM_TYPE = "type"
private const val PARAM_ITAG = "itag"
private const val PARAM_CPN = "cpn"
private const val PARAM_POT = "pot"
private const val PARAM_CVER = "cver"
private const val PARAM_SIGNATURE = "signature"
private const val PARAM_SIGNATURE_SPECIAL = "sig"
private const val PARAM_SIGNATURE_SPECIAL_MARK = "lsig"
private const val PARAM_EVENT_ID = "ei"
private const val PARAM_N = "n"

class VideoUrlHolder(private var url: String? = null,
                              private var cipher: String? = null,
                              private var signatureCipher: String? = null) {
    private var extractedSParam: String? = null
    private var realSignature: String? = null
    private var urlQuery: HttpUrl? = null

    fun getUrl(): String? {
        parseCipher()

        // Bypass query creation if url isn't transformed
        return urlQuery?.toString() ?: url
    }

    fun setUrl(url: String?) {
        this.url = url
    }

    /**
     * The URL was refused (see FormatUrlRefusedException): none, the format is the SABR URL's
     */
    fun clear() {
        url = null
        cipher = null
        signatureCipher = null
        urlQuery = null
        extractedSParam = null
        realSignature = null
    }

    /**
     * Contains segments list and durations (required for stream switch!!!)
     */
    fun getOtfInitUrl(): String? {
        return getUrl()?.let { "$it&sq=0" }
    }

    fun getOtfTemplateUrl(): String? {
        return getUrl()?.let { "$it&sq=\$Number$" }
    }

    fun getSParam(): String? {
        parseCipher()
        return extractedSParam
    }

    fun getSignature(): String? {
        return realSignature
    }

    fun setSignature(signature: String?) {
        if (signature != null) {
            setParam(PARAM_SIGNATURE_SPECIAL, signature)

            realSignature = signature
        }
    }

    fun getNParam(): String? {
        return getParam(PARAM_N)
    }

    fun setNParam(throttleCipher: String?) {
        setParam(PARAM_N, throttleCipher)
    }

    fun setClientVersion(clientVersion: String?) {
        setParam(PARAM_CVER, clientVersion)
    }

    fun setCpn(cpn: String?) {
        setParam(PARAM_CPN, cpn)
    }

    fun setPoToken(poToken: String?) {
        setParam(PARAM_POT, poToken)
    }

    fun getLanguage(): String? {
        val urlQuery = getUrlQuery() ?: return null
        val xtags = urlQuery.queryParameter("xtags") ?: return null

        // Example: acont=dubbed:lang=ar
        val xtagsQuery = Uri.parse("?${xtags.replace(":", "&")}")
        val lang = xtagsQuery.getQueryParameter("lang")
        val acont = xtagsQuery.getQueryParameter("acont")
        // original, descriptive, dubbed, dubbed-auto, secondary
        return if (lang != null && acont != null) String.format("%s (%s)", YouTubeHelper.exoNameFix(lang), acont) else lang
    }

    fun getParam(paramName: String?): String? {
        val queryString = getUrlQuery()

        if (queryString != null && paramName != null) {
            return queryString.queryParameter(paramName)
        }

        return null
    }

    fun setParam(paramName: String?, paramValue: String?) {
        val queryString = getUrlQuery()

        if (queryString != null && paramName != null && paramValue != null) {
            urlQuery = queryString.newBuilder().setQueryParameter(paramName, paramValue).build()
        }
    }

    private fun parseCipher() {
        if (url == null) { // items signatures are ciphered
            val cipherUri: String? = cipher ?: signatureCipher

            if (cipherUri != null) {
                val queryString = if (cipherUri.contains('?')) Uri.parse(cipherUri) else Uri.parse("?$cipherUri")
                url = queryString.getQueryParameter(PARAM_URL)
                extractedSParam = queryString.getQueryParameter(PARAM_S)
            }
        }
    }

    private fun getUrlQuery(): HttpUrl? {
        parseCipher()

        if (url == null) {
            return null
        }

        if (urlQuery == null) {
            urlQuery = url!!.toHttpUrlOrNull()
        }

        return urlQuery
    }
}
