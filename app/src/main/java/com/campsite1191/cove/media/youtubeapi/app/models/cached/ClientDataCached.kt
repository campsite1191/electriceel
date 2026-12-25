package com.campsite1191.cove.media.youtubeapi.app.models.cached

import com.campsite1191.cove.media.youtubeapi.app.models.ClientData
import com.campsite1191.cove.util.helpers.Helpers

class ClientDataCached private constructor(
    private val clientUrlValue: String?,
    private val clientIdValue: String?,
    private val clientSecretValue: String?
) : ClientData() {
    override fun toString(): String = Helpers.merge(DELIM, clientUrlValue, clientIdValue, clientSecretValue)

    override val clientId: String? get() = clientIdValue

    override val clientSecret: String? get() = clientSecretValue

    val clientUrlProp: String? get() = clientUrlValue

    fun validate(): Boolean = clientIdValue != null && clientSecretValue != null

    companion object {
        private const val DELIM = "%cdc%"

        fun fromString(spec: String?): ClientDataCached? {
            if (spec == null) {
                return null
            }

            val split = Helpers.split(spec, DELIM)

            return ClientDataCached(Helpers.parseStr(split, 0), Helpers.parseStr(split, 1), Helpers.parseStr(split, 2))
        }

        fun from(clientUrl: String?, clientData: ClientData?): ClientDataCached? {
            if (clientData == null) {
                return null
            }

            return ClientDataCached(clientUrl, clientData.clientId, clientData.clientSecret)
        }
    }
}
