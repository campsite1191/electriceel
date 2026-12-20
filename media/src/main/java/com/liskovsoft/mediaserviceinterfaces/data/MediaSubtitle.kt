package com.liskovsoft.mediaserviceinterfaces.data

interface MediaSubtitle {
    fun getBaseUrl(): String?
    fun isTranslatable(): Boolean
    fun getLanguageCode(): String?
    fun getVssId(): String?
    fun getName(): String?
    fun getMimeType(): String
    fun getCodecs(): String
    fun getType(): String?

    /**
     * In the language the video was made in: its uploaded subtitles in that language, else its auto-generated ones of its own audio (not
     * a dub's). One of a video's at most, none when its language isn't known. Never a translation.
     */
    fun isOriginal(): Boolean = false

    /**
     * In the language the video was made in, as [isOriginal], for the auto-generated subtitles: its auto-generated ones of its own audio
     * (not a dub's), else its uploaded ones in that language. One of a video's at most, none when its language isn't known. Never a
     * translation.
     */
    fun isOriginalAuto(): Boolean = false

    /**
     * The auto-generated subtitles of an auto-dubbed audio track: the transcript of the dub, which YouTube names "English
     * (auto-generated)" as it does the video's own. Never a translation.
     */
    fun isAutoDub(): Boolean = false
}
