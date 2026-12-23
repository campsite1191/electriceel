package com.campsite1191.cove.media.youtubeapi.feedback.models

import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = FeedbackReason.JsonSerializer2::class)
class FeedbackReason {
    private var mTitle: TextItem? = null

    private var mToken: String? = null

    fun getTitle(): String? = mTitle?.toString()

    fun getToken(): String? = mToken

    @Serializable
    internal data class JsonWire(
            val dismissalReasonTextRenderer: JsonWireDismissalReasonTextRenderer? = null
    ) {

        @Serializable
        internal data class JsonWireFeedbackEndpoint(
                val feedbackToken: String? = null
        )

        @Serializable
        internal data class JsonWireFeedback(
                val feedbackEndpoint: JsonWireFeedbackEndpoint? = null
        )

        @Serializable
        internal data class JsonWireDismissalReasonTextRenderer(
                val text: TextItem? = null,
                val feedback: JsonWireFeedback? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<FeedbackReason> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): FeedbackReason =
            FeedbackReason().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: FeedbackReason) {
            error("FeedbackReason is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.dismissalReasonTextRenderer }.mapNotNull { it?.text }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.dismissalReasonTextRenderer }.mapNotNull { it?.feedback }.mapNotNull { it?.feedbackEndpoint }.mapNotNull { it?.feedbackToken }.firstOrNull()
        value1?.let { mToken = it }
    }
}
