package com.campsite1191.cove.media.youtubeapi.panel.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.next.v2.gen.EngagementPanel

@Serializable
internal data class PanelResult(
    val content: EngagementPanel? = null
)