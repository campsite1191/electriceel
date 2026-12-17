package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface FormatInfoProvision {
    val isSynced: Boolean
    val isAuth: Boolean
    val eventId: String?
    val visitorMonitoringData: String?
    val ofParam: String?
    var clickTrackingParams: String?
    val isCacheActual: Boolean
    fun sync(formatInfo: MediaItemFormatInfo?)
}
