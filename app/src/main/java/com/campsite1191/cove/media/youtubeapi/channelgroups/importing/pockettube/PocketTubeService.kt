package com.campsite1191.cove.media.youtubeapi.channelgroups.importing.pockettube

import android.net.Uri
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup.Item
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.YouTubeInfoExtractor
import com.campsite1191.cove.media.youtubeapi.channelgroups.importing.GroupImportService
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemGroupImpl
import com.campsite1191.cove.media.youtubeapi.channelgroups.models.ItemImpl
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object PocketTubeService : GroupImportService {
    override fun importGroups(url: Uri): List<ItemGroup>? {
        val pocketTubeContent = YouTubeInfoExtractor.downloadWebpageSilent(url.toString()) ?: return null

        return parseGroups(pocketTubeContent)
    }

    override fun importGroups(file: File): List<ItemGroup>? {
        return parseGroups(file.readText())
    }

    private fun parseGroups(pocketTubeContent: String): List<ItemGroup>? {
        val root = runCatching { Json.parseToJsonElement(pocketTubeContent) as? JsonObject }.getOrNull()
            ?: return null

        // Find group names
        val groupNames = (root["ysc_collection"] as? JsonObject)?.keys ?: return null

        val result = mutableListOf<ItemGroup>()

        for (groupName in groupNames) {
            // Get groups content
            val channelIds = (root[groupName] as? JsonArray)?.mapNotNull { channel ->
                (channel as? JsonPrimitive)?.takeIf { it.isString }?.content
            } ?: continue

            val items: MutableList<Item> = mutableListOf()

            // channel id: UCsjTlfV61bBwzLLmenR5zmg
            channelIds.forEach { items.add(ItemImpl(channelId = it)) }

            result.add(ItemGroupImpl(title = groupName, itemList = items))
        }

        return result
    }
}
