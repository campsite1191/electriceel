package com.campsite1191.cove.media.mediaserviceinterfaces

import android.net.Uri
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup.Item
import io.reactivex.Observable
import java.io.File

interface ChannelGroupService {
    fun getChannelGroups(): List<ItemGroup>
    fun addChannelGroup(group: ItemGroup)
    fun removeChannelGroup(group: ItemGroup?)
    fun createChannelGroup(title: String, iconUrl: String?, channels: List<Item>): ItemGroup
    fun renameChannelGroup(channelGroup: ItemGroup, title: String)
    fun createChannel(channelId: String, title: String?, iconUrl: String?): Item
    fun findChannelGroupById(channelGroupId: String?): ItemGroup?
    fun findChannelGroupByTitle(title: String): ItemGroup?
    fun findChannelIdsForGroup(channelGroupId: String?): Array<String>?
    fun importGroupsObserve(uri: Uri): Observable<List<ItemGroup>>
    fun importGroupsObserve(file: File): Observable<List<ItemGroup>>
    fun exportData(data: String?)
    fun isEmpty(): Boolean
}
