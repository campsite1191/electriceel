package com.campsite1191.cove.media.youtubeapi.service.internal

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint

import android.util.Base64
import com.campsite1191.cove.media.googlecommon.common.models.auth.AuthHeader
import android.util.Log
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * The tokens a run made that the next one may take while they're valid, rather than wait for new ones at its first video: the
 * authorization header of the selected account (see YouTubeSignInService) and the TV client's poToken (see TvPoTokenProvider).
 * Kept in MediaServiceData, which writes them at once: a run can end (e.g. be killed) seconds after making them.
 */
internal object KeptTokens {
    private val TAG = KeptTokens::class.java.simpleName
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * @param account a hash of the refresh token of the account it's for: one isn't kept in the clear twice
     */
    @Serializable
    private data class KeptAuthHeader(
        val header: String? = null, val account: String? = null, val createdMs: Long = 0, val expiresMs: Long = 0
    )

    /**
     * @param userAgent the one BotGuard ran as when it was made (see TvPoTokenWebView4#USER_AGENT), null in one kept before it was
     * kept with it
     */
    @Serializable
    data class TvPoToken(
        val poToken: String, val visitorData: String, val livingRoomId: String, val expirationMs: Long, val userAgent: String? = null
    )

    /**
     * The header made for the account, while it's fresh (see YouTubeSignInService#updateAuthHeaders)
     */
    @JvmStatic
    fun loadAuthHeader(refreshToken: String?): AuthHeader? {
        refreshToken ?: return null
        val kept = load<KeptAuthHeader>(getData()?.keptAuthHeader) ?: return null
        val header = kept.header ?: return null

        return if (kept.account == hash(refreshToken)) AuthHeader(header, kept.createdMs, kept.expiresMs).takeIf { it.isFresh() } else null
    }

    @JvmStatic
    fun storeAuthHeader(refreshToken: String?, authHeader: AuthHeader?) {
        if (refreshToken == null || authHeader == null) {
            return
        }

        getData()?.keptAuthHeader = toJson(KeptAuthHeader(authHeader.header, hash(refreshToken), authHeader.createdMs, authHeader.expiresMs))
    }

    /**
     * E.g. a request with it got 401: the next run doesn't take it. Only when it's the one kept.
     */
    @JvmStatic
    fun clearAuthHeader(header: String) {
        val data = getData() ?: return

        if (load<KeptAuthHeader>(data.keptAuthHeader)?.header == header) {
            data.keptAuthHeader = null
        }
    }

    /**
     * Null when it's expired, or BotGuard ran as another user agent when it was made: e.g. the Mac one of the runs before an update,
     * whose weaker tokens SABR's server held as pending attestation (see TvPoTokenWebView4#USER_AGENT). One of those is kept till it
     * expires, hours later.
     *
     * @param userAgent the one BotGuard runs as now
     */
    fun loadTvPoToken(userAgent: String): TvPoToken? =
        load<TvPoToken>(getData()?.keptTvPoToken)
            ?.takeIf { System.currentTimeMillis() < it.expirationMs && it.userAgent == userAgent }

    fun storeTvPoToken(poToken: TvPoToken) {
        getData()?.keptTvPoToken = toJson(poToken)
    }

    /**
     * E.g. it failed: the next run doesn't take it
     */
    fun clearTvPoToken() {
        val data = getData() ?: return

        if (data.keptTvPoToken != null) {
            data.keptTvPoToken = null
        }
    }

    /**
     * Of visitor data (url-encoded base64 of a protobuf): its first field, the visitor's id. The data of the same visitor changes with
     * each page (its other fields have the time), the id doesn't. Null when it's not visitor data.
     */
    @JvmStatic
    fun visitorIdOf(visitorData: String?): String? {
        visitorData ?: return null

        val base64 = visitorData.replace("%3D", "=").replace("%2B", "+").replace("%2F", "/").replace('-', '+').replace('_', '/')
        val bytes = try {
            Base64.decode(base64, Base64.DEFAULT)
        } catch (e: IllegalArgumentException) {
            return null
        }

        // Field 1, a string
        if (bytes.size < 2 || bytes[0] != 0x0A.toByte()) {
            return null
        }

        val length = bytes[1].toInt()

        return if (length in 1..(bytes.size - 2)) String(bytes, 2, length, Charsets.US_ASCII) else null
    }

    private inline fun <reified T> load(value: String?): T? {
        return try {
            value?.let { json.decodeFromString<T>(it) }
        } catch (e: Exception) {
            Log.e(TAG, String.format("Can't read a kept token: %s", e.message))
            null
        }
    }

    private inline fun <reified T> toJson(value: T): String = json.encodeToString(value)

    private fun getData(): MediaServiceData? = if (GlobalPreferencesEntryPoint.isInitialized()) MediaServiceData.instance() else null

    private fun hash(text: String): String {
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
