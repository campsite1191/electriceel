package com.campsite1191.cove.media.youtubeapi.channelgroups.importing.grayjay

import android.net.Uri
import androidx.core.net.toUri
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup.Item
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.YouTubeInfoExtractor
import com.campsite1191.cove.media.youtubeapi.channelgroups.importing.GroupImportService
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemGroupImpl
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemImpl
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal object GrayJayService : GroupImportService {
    // Ignore the keys the models don't declare and accept a loose syntax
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

    override fun importGroups(file: File): List<ItemGroup>? = parseGroups(file.readText())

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
            group.urls?.forEach { items.add(ItemImpl(channelId = YouTubeHelper.extractChannelId(it.toUri()))) }

            result.add(ItemGroupImpl(group.id, group.name, group.image?.url, items))
        }

        return result
    }
}
