package com.campsite1191.cove.media.youtubeapi.app.potokencloud

import kotlinx.serialization.Serializable

import com.campsite1191.cove.util.helpers.Helpers

private const val DELIM: String = "%pot%"

@Serializable
internal data class PoTokenResponse(
    var visitorData: String? = null,
    val placeholderPoToken: String? = null,
    val poToken: String? = null,
    val mintRefreshDate: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    override fun toString(): String {
        return Helpers.merge(DELIM, visitorData, placeholderPoToken, poToken, mintRefreshDate, timestamp)
    }

    companion object {
        @JvmStatic
        fun fromString(spec: String?): PoTokenResponse? {
            if (spec == null)
                return null

            val split = Helpers.split(spec, DELIM)

            val visitorData = Helpers.parseStr(split, 0)
            val placeholderPoToken = Helpers.parseStr(split, 1)
            val poToken = Helpers.parseStr(split, 2)
            val mintRefreshDate = Helpers.parseStr(split, 3)
            val timestamp = Helpers.parseLong(split, 4)

            return PoTokenResponse(visitorData, placeholderPoToken, poToken, mintRefreshDate, timestamp)
        }
    }
}

@Serializable
internal data class PoTokenPart1Response(
    val requestKey: String? = null,
    val botguardResponse: String? = null
)
