package com.campsite1191.cove.media.youtubeapi.app.models.cached

import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.app.models.PlayerData

class PlayerDataCached(
    private val mPlayerUrl: String?,
    private val mClientPlaybackNonceFunction: String?,
    private val mRawClientPlaybackNonceFunction: String?,
    private val mDecipherFunction: String?,
    private val mSignatureTimestamp: String?,
) : PlayerData() {
    override fun toString(): String {
        return Helpers.merge(
            DELIM, mPlayerUrl, mClientPlaybackNonceFunction, mRawClientPlaybackNonceFunction, mDecipherFunction, mSignatureTimestamp
        )
    }

    override fun getClientPlaybackNonceFunction(): String? = mClientPlaybackNonceFunction

    override fun getRawClientPlaybackNonceFunction(): String? = mRawClientPlaybackNonceFunction

    override fun getDecipherFunction(): String? = mDecipherFunction

    override fun getSignatureTimestamp(): String? = mSignatureTimestamp

    fun getPlayerUrl(): String? = mPlayerUrl

    fun validate(): Boolean {
        return mClientPlaybackNonceFunction != null && mRawClientPlaybackNonceFunction != null && mDecipherFunction != null &&
            mSignatureTimestamp != null
    }

    companion object {
        private const val DELIM = "%pdc%"

        @JvmStatic
        fun fromString(spec: String?): PlayerDataCached? {
            if (spec == null) {
                return null
            }

            val split = Helpers.split(spec, DELIM)

            return PlayerDataCached(
                Helpers.parseStr(split, 0),
                Helpers.parseStr(split, 1),
                Helpers.parseStr(split, 2),
                Helpers.parseStr(split, 3),
                Helpers.parseStr(split, 4)
            )
        }

        @JvmStatic
        fun from(playerUrl: String?, playerData: PlayerData?): PlayerDataCached? {
            if (playerData == null) {
                return null
            }

            return PlayerDataCached(
                playerUrl,
                playerData.getClientPlaybackNonceFunction(),
                playerData.getRawClientPlaybackNonceFunction(),
                playerData.getDecipherFunction(),
                playerData.getSignatureTimestamp()
            )
        }
    }
}
