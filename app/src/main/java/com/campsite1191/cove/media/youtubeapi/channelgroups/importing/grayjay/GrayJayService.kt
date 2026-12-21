package com.campsite1191.cove.media.youtubeapi.channelgroups.importing.grayjay

import android.net.Uri
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup.Item
import com.campsite1191.cove.media.youtubeapi.channelgroups.importing.GroupImportService
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemGroupImpl
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemImpl
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.YouTubeInfoExtractor
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File

internal object GrayJayService: GroupImportService {
    // Lenient like Gson's parser, which also ignores the keys the models don't declare
    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }

    @Serializable
    private data class GrayJayGroup(
        val id: String,
        val name: String,
        val image: GrayJayImage? = null,
        val urls: List<String>? = null,
        val creationTime: Int? = null
    ) {
        @Serializable
        data class GrayJayImage(
            val url: String? = null
        )
    }

    override fun importGroups(url: Uri): List<ItemGroup>? {
        val grayJayContent = YouTubeInfoExtractor.downloadWebpageSilent(url.toString()) ?: return null

        return parseGroups(grayJayContent)
    }

    override fun importGroups(file: File): List<ItemGroup>? {
        return parseGroups(file.readText())
    }

    private fun parseGroups(grayJayContent: String): List<ItemGroup>? {
        // replace:
        // "{ => {
        // }" => }
        // \" => "

        val grayJayContentFixed = grayJayContent
            .replace("\"{", "{")
            .replace("}\"", "}")
            .replace("\\\"", "\"")

        val response: List<GrayJayGroup> = try {
            json.decodeFromString(grayJayContentFixed)
        } catch (e: SerializationException) {
            return null
        }

        val result = mutableListOf<ItemGroup>()

        for (group in response) {
            val items: MutableList<Item> = mutableListOf()

            // channel url: https://www.youtube.com/channel/UCbWcXB0PoqOsAvAdfzWMf0w
            group.urls?.forEach { items.add(ItemImpl(channelId = YouTubeHelper.extractChannelId(Uri.parse(it)))) }

            result.add(ItemGroupImpl(group.id, group.name, group.image?.url, items))
        }

        return result
    }
}