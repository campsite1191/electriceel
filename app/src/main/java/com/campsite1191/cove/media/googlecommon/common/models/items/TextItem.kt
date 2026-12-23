package com.campsite1191.cove.media.googlecommon.common.models.items

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = TextItem.JsonSerializer2::class)
class TextItem {
    private var mText1: String? = null

    private var mText2: String? = null

    private var mText3: String? = null

    private var mFullText: String? = null

    fun getText(): CharSequence? = ServiceHelper.combineText(mText1, mText2, mText3, mFullText)

    override fun toString(): String = Helpers.toString(getText()) ?: ""

    @Serializable
    internal data class JsonWire(
            val runs: List<JsonWireRunsItem?>? = null,
            val simpleText: String? = null
    ) {

        @Serializable
        internal data class JsonWireRunsItem(
                val text: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<TextItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): TextItem =
            TextItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: TextItem) {
            error("TextItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value0?.let { mText1 = it }
        val value1 = listOf(wire).mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.text }.firstOrNull()
        value1?.let { mText2 = it }
        val value2 = listOf(wire).mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(2) }.mapNotNull { it?.text }.firstOrNull()
        value2?.let { mText3 = it }
        val value3 = listOf(wire).mapNotNull { it?.simpleText }.firstOrNull()
        value3?.let { mFullText = it }
    }
}
