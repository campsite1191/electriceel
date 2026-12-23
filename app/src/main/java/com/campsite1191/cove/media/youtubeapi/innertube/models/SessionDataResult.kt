package com.campsite1191.cove.media.youtubeapi.innertube.models

import androidx.core.view.isNotEmpty
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable(with = SessionDataResult.JsonSerializer::class)
internal class SessionDataResult {
    var ytcfg: YtCfg? = null
        private set

    val deviceInfo: DeviceInfo?
        get() = ytcfg?.deviceInfo

    val apiKey: String?
        get() = ytcfg?.apiKey

    internal object JsonSerializer : KSerializer<SessionDataResult> {
        override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

        override fun deserialize(decoder: Decoder): SessionDataResult {
            val element = decoder.decodeSerializableValue(JsonElement.serializer())
            val result = SessionDataResult()
            if (element is JsonArray) {
                val ytcfgElement = (element.getOrNull(0) as? JsonArray)?.getOrNull(2)
                if (ytcfgElement != null) {
                    runCatching { APP_JSON.decodeFromJsonElement(YtCfg.serializer(), ytcfgElement) }
                        .getOrNull()?.let { result.ytcfg = it }
                }
            }
            return result
        }

        override fun serialize(encoder: Encoder, value: SessionDataResult) {
            error("SessionDataResult is decode-only")
        }
    }
}

@Serializable(with = YtCfg.JsonSerializer::class)
internal class YtCfg {
    var apiKey: String? = null
        private set

    var deviceInfo: DeviceInfo? = null
        private set

    internal object JsonSerializer : KSerializer<YtCfg> {
        override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

        override fun deserialize(decoder: Decoder): YtCfg {
            val element = decoder.decodeSerializableValue(JsonElement.serializer())
            val result = YtCfg()
            if (element is JsonArray) {
                (element.getOrNull(1) as? JsonPrimitive)?.takeIf { it.isString }?.let { result.apiKey = it.content }
                val deviceElement = (element.getOrNull(0) as? JsonArray)?.getOrNull(0)
                if (deviceElement != null) {
                    runCatching { APP_JSON.decodeFromJsonElement(DeviceInfo.serializer(), deviceElement) }
                        .getOrNull()?.let { result.deviceInfo = it }
                }
            }
            return result
        }

        override fun serialize(encoder: Encoder, value: YtCfg) {
            error("YtCfg is decode-only")
        }
    }
}

@Serializable(with = DeviceInfo.JsonSerializer::class)
internal class DeviceInfo {
    var hl: String? = null
        private set

    var gl: String? = null
        private set

    var remoteHost: String? = null
        private set

    var visitorData: String? = null
        private set

    var clientVersion: String? = null
        private set

    var osName: String? = null
        private set

    var osVersion: String? = null
        private set

    private var configInfo: List<String?>? = null

    val appInstallData: String?
        get() = configInfo?.last()

    var timeZone: String? = null
        private set

    var browserName: String? = null
        private set

    var browserVersion: String? = null
        private set

    var deviceMake: String? = null
        private set

    var deviceModel: String? = null
        private set

    var deviceExperimentId: String? = null
        private set

    var rolloutToken: String? = null
        private set

    internal object JsonSerializer : KSerializer<DeviceInfo> {
        override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

        override fun deserialize(decoder: Decoder): DeviceInfo {
            val element = decoder.decodeSerializableValue(JsonElement.serializer())
            val result = DeviceInfo()
            if (element is JsonArray) {
                fun stringAt(index: Int): String? = (element.getOrNull(index) as? JsonPrimitive)?.takeIf { it.isString }?.content

                result.hl = stringAt(0)
                result.gl = stringAt(1)
                result.remoteHost = stringAt(3)
                result.visitorData = stringAt(13)
                result.clientVersion = stringAt(16)
                result.osName = stringAt(17)
                result.osVersion = stringAt(18)
                result.configInfo = (element.getOrNull(61) as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.takeIf { item -> item.isString }?.content }
                    ?.takeIf { it.isNotEmpty() }
                result.timeZone = stringAt(79)
                result.browserName = stringAt(86)
                result.browserVersion = stringAt(87)
                result.deviceMake = stringAt(11)
                result.deviceModel = stringAt(12)
                result.deviceExperimentId = stringAt(103)
                result.rolloutToken = stringAt(107)
            }
            return result
        }

        override fun serialize(encoder: Encoder, value: DeviceInfo) {
            error("DeviceInfo is decode-only")
        }
    }
}
