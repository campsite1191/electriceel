package com.campsite1191.cove.media.youtubeapi.app.nsigsolver.runtime

import kotlinx.serialization.Serializable

@Serializable
internal data class SolverOutput(
    val type: String,
    val error: String? = null,
    val preprocessed_player: String? = null,
    val responses: List<ResponseData> = emptyList()
)

@Serializable
internal data class ResponseData(
    val type: String,
    val error: String? = null,
    val data: Map<String, String> = emptyMap()
)
