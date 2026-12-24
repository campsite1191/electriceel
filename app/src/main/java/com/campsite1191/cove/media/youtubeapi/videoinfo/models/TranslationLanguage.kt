package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = TranslationLanguage.JsonSerializer2::class)
class TranslationLanguage {
    private var languageCodeValue: String? = null

    private var languageNameValue: TextItem? = null

    /**
     * Of one kept between the runs (see TranslationLanguagesCache)
     */
    private var keptLanguageName: String? = null

    constructor()

    constructor(languageCode: String?, languageName: String?) {
        languageCodeValue = languageCode
        keptLanguageName = languageName
    }

    val languageCode: String?
        get() = languageCodeValue

    val languageName: String?
        get() = if (languageNameValue != null) languageNameValue.toString() else keptLanguageName

    @Serializable
    internal data class JsonWire(
        val languageCode: String? = null,
        val languageName: TextItem? = null
    )

    internal object JsonSerializer2 : KSerializer<TranslationLanguage> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): TranslationLanguage = TranslationLanguage().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: TranslationLanguage) {
            error("TranslationLanguage is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.languageCode }.firstOrNull()
        value0?.let { languageCodeValue = it }
        val value1 = listOf(wire).mapNotNull { it?.languageName }.firstOrNull()
        value1?.let { languageNameValue = it }
    }
}
