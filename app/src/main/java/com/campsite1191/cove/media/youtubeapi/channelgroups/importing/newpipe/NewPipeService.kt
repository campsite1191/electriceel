package com.campsite1191.cove.media.youtubeapi.channelgroups.importing.newpipe

import android.net.Uri
import com.campsite1191.cove.media.googleapi.youtubedata3.YouTubeDataServiceInt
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

internal object NewPipeService: GroupImportService {
    // Lenient like Gson's parser, which also ignores app_version and the other undeclared keys
    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }

    @Serializable
    private data class NewPipeSubscriptionsGroup(
        val subscriptions: List<SubscriptionsItem>? = null
    ) {
        @Serializable
        data class SubscriptionsItem(
            val service_id: Int? = null,
            val url: String? = null,
            val name: String? = null
        )
    }

    override fun importGroups(url: Uri): List<ItemGroup>? {
        val grayJayContent = YouTubeInfoExtractor.downloadWebpageSilent(url.toString()) ?: return null

        return parseGroups(grayJayContent)
    }

    override fun importGroups(file: File): List<ItemGroup>? {
        return parseGroups(file.readText())
    }

    private fun parseGroups(newPipeContent: String): List<ItemGroup>? {
        val response: NewPipeSubscriptionsGroup = try {
            json.decodeFromString(newPipeContent)
        } catch (e: SerializationException) {
            return null
        }

        val result = mutableListOf<ItemGroup>()

        val items: MutableList<Item> = mutableListOf()

        // channel url: https://www.youtube.com/channel/UCbWcXB0PoqOsAvAdfzWMf0w
        response.subscriptions?.forEach { items.add(ItemImpl(channelId = YouTubeHelper.extractChannelId(Uri.parse(it.url)), title = it.name)) }

        // Get channels thumbs and titles
        val metadata = YouTubeDataServiceInt.getChannelMetadata(*items.mapNotNull { it.channelId }.toTypedArray())
        val newItems = metadata?.map { ItemImpl(it.channelId, it.title, it.cardImageUrl) }

        result.add(ItemGroupImpl(title = "subscriptions", itemList = newItems?.toMutableList() ?: items))

        return result
    }
}