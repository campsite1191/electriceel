package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface Command {
    val type: Int
    val videoId: String?
    val playlistId: String?
    val currentTimeMs: Long
    val deviceName: String?
    val deviceId: String?
    val playlistIndex: Int
    val volume: Int
    val delta: Int
    val key: Int
    val isVoiceStarted: Boolean
    val subLanguageCode: String?

    companion object {
        const val TYPE_UNDEFINED = -1
        const val TYPE_OPEN_VIDEO = 0
        const val TYPE_SEEK = 1
        const val TYPE_PLAY = 2
        const val TYPE_PAUSE = 3
        const val TYPE_GET_STATE = 4
        const val TYPE_CONNECTED = 5
        const val TYPE_DISCONNECTED = 6
        const val TYPE_UPDATE_PLAYLIST = 7
        const val TYPE_NEXT = 8
        const val TYPE_PREVIOUS = 9
        const val TYPE_VOLUME = 10
        const val TYPE_IDLE = 11
        const val TYPE_STOP = 12
        const val TYPE_DPAD = 13
        const val TYPE_VOICE = 14
        const val TYPE_SUBTITLES = 15
        const val KEY_UNDEFINED = -1
        const val KEY_UP = 0
        const val KEY_DOWN = 1
        const val KEY_LEFT = 2
        const val KEY_RIGHT = 3
        const val KEY_ENTER = 4
        const val KEY_BACK = 5
    }
}
