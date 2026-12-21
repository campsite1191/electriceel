package com.campsite1191.cove.media.youtubeapi.app.models.cached

import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.app.models.ClientData

class ClientDataCached private constructor(
    private val mClientUrl: String?,
    private val mClientId: String?,
    private val mClientSecret: String?,
) : ClientData() {
    override fun toString(): String {
        return Helpers.merge(DELIM, mClientUrl, mClientId, mClientSecret)
    }

    override fun getClientId(): String? = mClientId

    override fun getClientSecret(): String? = mClientSecret

    fun getClientUrl(): String? = mClientUrl

    fun validate(): Boolean {
        return mClientId != null && mClientSecret != null
    }

    companion object {
        private const val DELIM = "%cdc%"

        @JvmStatic
        fun fromString(spec: String?): ClientDataCached? {
            if (spec == null) {
                return null
            }

            val split = Helpers.split(spec, DELIM)

            return ClientDataCached(Helpers.parseStr(split, 0), Helpers.parseStr(split, 1), Helpers.parseStr(split, 2))
        }

        @JvmStatic
        fun from(clientUrl: String?, clientData: ClientData?): ClientDataCached? {
            if (clientData == null) {
                return null
            }

            return ClientDataCached(clientUrl, clientData.getClientId(), clientData.getClientSecret())
        }
    }
}
