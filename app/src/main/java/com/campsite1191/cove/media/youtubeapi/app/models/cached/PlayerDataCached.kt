package com.campsite1191.cove.media.youtubeapi.app.models.cached

import com.campsite1191.cove.media.youtubeapi.app.models.PlayerData
import com.campsite1191.cove.util.helpers.Helpers

class PlayerDataCached(
    private val playerUrlValue: String?,
    private val clientPlaybackNonceFunctionValue: String?,
    private val rawClientPlaybackNonceFunctionValue: String?,
    private val decipherFunctionValue: String?,
    private val signatureTimestampValue: String?
) : PlayerData() {
    override fun toString(): String = Helpers.merge(
        DELIM,
        playerUrlValue,
        clientPlaybackNonceFunctionValue,
        rawClientPlaybackNonceFunctionValue,
        decipherFunctionValue,
        signatureTimestampValue
    )

    override val clientPlaybackNonceFunction: String? get() = clientPlaybackNonceFunctionValue

    override val rawClientPlaybackNonceFunction: String? get() = rawClientPlaybackNonceFunctionValue

    override val decipherFunctionProp: String? get() = decipherFunctionValue

    override val signatureTimestampProp: String? get() = signatureTimestampValue

    val playerUrlProp: String? get() = playerUrlValue

    fun validate(): Boolean = clientPlaybackNonceFunctionValue != null && rawClientPlaybackNonceFunctionValue != null && decipherFunctionValue != null &&
        signatureTimestampValue != null

    companion object {
        private const val DELIM = "%pdc%"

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

        fun from(playerUrl: String?, playerData: PlayerData?): PlayerDataCached? {
            if (playerData == null) {
                return null
            }

            return PlayerDataCached(
                playerUrl,
                playerData.clientPlaybackNonceFunction,
                playerData.rawClientPlaybackNonceFunction,
                playerData.decipherFunctionProp,
                playerData.signatureTimestampProp
            )
        }
    }
}
