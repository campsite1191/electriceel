package com.liskovsoft.mediaserviceinterfaces.data

interface FormatInfoProvision {
    fun isSynced(): Boolean
    fun isAuth(): Boolean
    fun getEventId(): String?
    fun getVisitorMonitoringData(): String?
    fun getOfParam(): String?
    fun getClickTrackingParams(): String?
    fun setClickTrackingParams(clickTrackingParams: String?)
    fun isCacheActual(): Boolean
    fun sync(formatInfo: MediaItemFormatInfo?)
}
