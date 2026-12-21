package com.campsite1191.cove.youtubeapi.channelgroups.importing

import android.net.Uri
import com.campsite1191.cove.mediaserviceinterfaces.data.ItemGroup
import java.io.File

internal interface GroupImportService {
    fun importGroups(url: Uri): List<ItemGroup>?
    fun importGroups(file: File): List<ItemGroup>?
}
