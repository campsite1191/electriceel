package com.campsite1191.cove.media.googlecommon.common.models.auth.info

import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = AccountInt.JsonSerializer2::class)
class AccountInt {
    private var mName: TextItem? = null

    private var mEmail: TextItem? = null

    private var mChannelName: TextItem? = null

    private var mAccountThumbnails: List<Thumbnail>? = null

    private var mIsSelected: Boolean = false

    private var mIsDisabled: Boolean = false

    private var mHasChannel: Boolean = false

    private var mPageIdTokens: List<String>? = null

    fun getName(): String? = mName?.toString()

    fun getEmail(): String? = mEmail?.toString()

    fun getChannelName(): String? = mChannelName?.toString()

    fun getThumbnails(): List<Thumbnail>? = mAccountThumbnails

    fun isSelected(): Boolean = mIsSelected

    fun isDisabled(): Boolean = mIsDisabled

    /**
     * Every YouTube account has a channel<br/>
     * This method could be served as a simple testing<br/>
     * whether the account is belongs to YouTube
     */
    fun hasChannel(): Boolean = mHasChannel

    /**
     * This token token used along with the access token to support restricted videos
     */
    fun getPageIdToken(): String? = mPageIdTokens?.get(0)

    @Serializable
    internal data class JsonWire(
            val accountName: TextItem? = null,
            val accountByline: TextItem? = null,
            val channelHandle: TextItem? = null,
            val accountPhoto: JsonWireAccountPhoto? = null,
            val isSelected: Boolean? = null,
            val isDisabled: Boolean? = null,
            val hasChannel: Boolean? = null,
            val serviceEndpoint: JsonWireServiceEndpoint? = null
    ) {

        @Serializable
        internal data class JsonWireAccountPhoto(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWirePageIdToken(
                val pageId: String? = null
        )

        @Serializable
        internal data class JsonWireSupportedTokensItem(
                val pageIdToken: JsonWirePageIdToken? = null
        )

        @Serializable
        internal data class JsonWireSelectActiveIdentityEndpoint(
                val supportedTokens: List<JsonWireSupportedTokensItem?>? = null
        )

        @Serializable
        internal data class JsonWireServiceEndpoint(
                val selectActiveIdentityEndpoint: JsonWireSelectActiveIdentityEndpoint? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<AccountInt> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): AccountInt =
            AccountInt().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: AccountInt) {
            error("AccountInt is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.accountName }.firstOrNull()
        value0?.let { mName = it }
        val value1 = listOf(wire).mapNotNull { it?.accountByline }.firstOrNull()
        value1?.let { mEmail = it }
        val value2 = listOf(wire).mapNotNull { it?.channelHandle }.firstOrNull()
        value2?.let { mChannelName = it }
        val value3 = listOf(wire).mapNotNull { it?.accountPhoto }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value4?.let { mAccountThumbnails = it }
        val value5 = listOf(wire).mapNotNull { it?.isSelected }.firstOrNull()
        value5?.let { mIsSelected = it }
        val value6 = listOf(wire).mapNotNull { it?.isDisabled }.firstOrNull()
        value6?.let { mIsDisabled = it }
        val value7 = listOf(wire).mapNotNull { it?.hasChannel }.firstOrNull()
        value7?.let { mHasChannel = it }
        val value8 = listOf(wire).mapNotNull { it?.serviceEndpoint }.mapNotNull { it?.selectActiveIdentityEndpoint }.mapNotNull { it?.supportedTokens }.flatMap { it ?: emptyList() }.mapNotNull { it?.pageIdToken }.mapNotNull { it?.pageId }.takeIf { it.isNotEmpty() }
        val value9 = value8?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value9?.let { mPageIdTokens = it }
    }
}
