package com.campsite1191.cove.media.mediaserviceinterfaces.data

interface FormatInfoProvision {
    val isSynced: Boolean
    val isAuth: Boolean
    val eventId: String?
    val visitorMonitoringData: String?
    val ofParam: String?
    val clickTrackingParams: String?
    fun setClickTrackingParams(clickTrackingParams: String?)
    val isCacheActual: Boolean
    fun sync(formatInfo: MediaItemFormatInfo?)
}
