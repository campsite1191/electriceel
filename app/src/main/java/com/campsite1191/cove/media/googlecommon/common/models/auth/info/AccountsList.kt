package com.campsite1191.cove.media.googlecommon.common.models.auth.info

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = AccountsList.JsonSerializer2::class)
class AccountsList {
    private var mAccounts: List<AccountInt>? = null

    fun getAccounts(): List<AccountInt>? = mAccounts

    @Serializable
    internal data class JsonWire(
            val contents: List<JsonWireContentsItem?>? = null
    ) {

        @Serializable
        internal data class JsonWireContentsItem3(
                val accountItem: AccountInt? = null
        )

        @Serializable
        internal data class JsonWireAccountItemSectionRenderer(
                val contents: List<JsonWireContentsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireContentsItem2(
                val accountItemSectionRenderer: JsonWireAccountItemSectionRenderer? = null
        )

        @Serializable
        internal data class JsonWireAccountSectionListRenderer(
                val contents: List<JsonWireContentsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireContentsItem(
                val accountSectionListRenderer: JsonWireAccountSectionListRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<AccountsList> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): AccountsList =
            AccountsList().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: AccountsList) {
            error("AccountsList is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.accountSectionListRenderer }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.accountItemSectionRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.mapNotNull { it?.accountItem }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mAccounts = it }
    }
}
