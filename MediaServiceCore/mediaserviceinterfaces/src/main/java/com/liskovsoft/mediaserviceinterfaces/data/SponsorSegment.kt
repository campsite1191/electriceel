package com.liskovsoft.mediaserviceinterfaces.data

/**
 * <a href="https://wiki.sponsor.ajay.app/w/Segment_Categories">Segment specs</a><br/>
 * <a href="https://wiki.sponsor.ajay.app/w/API_Docs">Segment API</a><br/>
 */
@JvmSuppressWildcards
interface SponsorSegment {
    val startMs: Long
    val endMs: Long
    val category: String?
    val action: String?

    companion object {
        const val CATEGORY_SPONSOR = "sponsor"
        const val CATEGORY_INTRO = "intro"
        const val CATEGORY_OUTRO = "outro"
        const val CATEGORY_INTERACTION = "interaction"
        const val CATEGORY_SELF_PROMO = "selfpromo"
        const val CATEGORY_MUSIC_OFF_TOPIC = "music_offtopic"
        const val CATEGORY_PREVIEW_RECAP = "preview"
        const val CATEGORY_POI_HIGHLIGHT = "poi_highlight"
        const val CATEGORY_FILLER = "filler"
        const val ACTION_SKIP = "skip"
        const val ACTION_MUTE = "mute"
    }
}
