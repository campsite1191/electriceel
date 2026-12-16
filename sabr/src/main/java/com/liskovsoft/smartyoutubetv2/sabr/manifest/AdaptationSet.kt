package com.liskovsoft.smartyoutubetv2.sabr.manifest

import java.util.Collections

/**
 * Represents a set of interchangeable encoded versions of a media content component.
 */
open class AdaptationSet(
    /**
     * A non-negative identifier for the adaptation set that's unique in the scope of its containing
     * period, or {@link #ID_UNSET} if not specified.
     */
    @JvmField val id: Int,
    /**
     * The type of the adaptation set. One of the {@link androidx.media3.common.C}
     * {@code TRACK_TYPE_*} constants.
     */
    @JvmField val type: Int,
    /**
     * {@link Representation}s in the adaptation set.
     */
    representations: List<Representation>
) {
    /**
     * {@link Representation}s in the adaptation set.
     */
    @JvmField
    val representations: List<Representation> = Collections.unmodifiableList(representations)

    companion object {
        /**
         * Value of {@link #id} indicating no value is set.=
         */
        const val ID_UNSET = -1
    }
}
