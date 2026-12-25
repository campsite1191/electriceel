package com.campsite1191.cove.media.youtubeapi.feedback.models

import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = FeedbackResponse.JsonSerializer2::class)
class FeedbackResponse {
    private var isProcessedValue: Boolean = false

    private var reasonsValue: List<FeedbackReason>? = null

    private var titleValue: TextItem? = null

    fun isProcessed(): Boolean = isProcessedValue

    val reasonsProp: List<FeedbackReason>? get() = reasonsValue

    val titleProp: String? get() = titleValue?.toString()

    @Serializable
    internal data class JsonWire(
        val feedbackResponses: List<JsonWireFeedbackResponsesItem?>? = null
    ) {

        @Serializable
        internal data class JsonWireDismissalFollowUpRenderer(
            val reasons: List<FeedbackReason?>? = null,
            val dismissalReasonsPrompt: TextItem? = null
        )

        @Serializable
        internal data class JsonWireFollowUpDialog(
            val dismissalFollowUpRenderer: JsonWireDismissalFollowUpRenderer? = null
        )

        @Serializable
        internal data class JsonWireFeedbackResponsesItem(
            val isProcessed: Boolean? = null,
            val followUpDialog: JsonWireFollowUpDialog? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<FeedbackResponse> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): FeedbackResponse = FeedbackResponse().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: FeedbackResponse) {
            error("FeedbackResponse is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.feedbackResponses }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.isProcessed }.firstOrNull()
        value0?.let { isProcessedValue = it }
        val value1 = listOf(wire).mapNotNull { it?.feedbackResponses }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.followUpDialog }.mapNotNull { it?.dismissalFollowUpRenderer }.mapNotNull { it?.reasons }.firstOrNull()
        val value2 = value1?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value2?.let { reasonsValue = it }
        val value3 = listOf(wire).mapNotNull { it?.feedbackResponses }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.followUpDialog }.mapNotNull { it?.dismissalFollowUpRenderer }.mapNotNull { it?.dismissalReasonsPrompt }.firstOrNull()
        value3?.let { titleValue = it }
    }
}
