package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface MediaSubtitle {
    val baseUrl: String?
    val isTranslatable: Boolean
    val languageCode: String?
    val vssId: String?
    val name: String?
    val mimeType: String?
    val codecs: String?
    val type: String?

    /**
     * In the language the video was made in: its uploaded subtitles in that language, else its auto-generated ones of its own audio (not
     * a dub's). One of a video's at most, none when its language isn't known. Never a translation.
     */
    val isOriginal: Boolean
        get() = false

    /**
     * In the language the video was made in, as #isOriginal, for the auto-generated subtitles: its auto-generated ones of its own audio
     * (not a dub's), else its uploaded ones in that language. One of a video's at most, none when its language isn't known. Never a
     * translation.
     */
    val isOriginalAuto: Boolean
        get() = false

    /**
     * The auto-generated subtitles of an auto-dubbed audio track: the transcript of the dub, which YouTube names "English
     * (auto-generated)" as it does the video's own. Never a translation.
     */
    val isAutoDub: Boolean
        get() = false
}
