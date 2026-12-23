package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem

@Serializable(with = TranslationLanguage.JsonSerializer2::class)
class TranslationLanguage {
    private var mLanguageCode: String? = null

    private var mLanguageName: TextItem? = null

    /**
     * Of one kept between the runs (see TranslationLanguagesCache)
     */
    private var mKeptLanguageName: String? = null

    constructor()

    constructor(languageCode: String?, languageName: String?) {
        mLanguageCode = languageCode
        mKeptLanguageName = languageName
    }

    val languageCode: String?
        get() = mLanguageCode

    val languageName: String?
        get() = if (mLanguageName != null) mLanguageName.toString() else mKeptLanguageName

    @Serializable
    internal data class JsonWire(
            val languageCode: String? = null,
            val languageName: TextItem? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<TranslationLanguage> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): TranslationLanguage =
            TranslationLanguage().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: TranslationLanguage) {
            error("TranslationLanguage is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.languageCode }.firstOrNull()
        value0?.let { mLanguageCode = it }
        val value1 = listOf(wire).mapNotNull { it?.languageName }.firstOrNull()
        value1?.let { mLanguageName = it }
    }
}
