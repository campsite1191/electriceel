package com.liskovsoft.smartyoutubetv2.sabr.manifest

import androidx.annotation.Nullable
import androidx.media3.common.C
import java.util.Collections

/**
 * Encapsulates media content components over a contiguous period of time.
 */
open class Period(
    /**
     * The period identifier, if one exists.
     */
    @Nullable @JvmField val id: String?,
    /**
     * The start time of the period in milliseconds.
     */
    @JvmField val startMs: Long,
    /**
     * The adaptation sets belonging to the period.
     */
    adaptationSets: List<AdaptationSet>
) {
    /**
     * The adaptation sets belonging to the period.
     */
    @JvmField
    val adaptationSets: List<AdaptationSet> = Collections.unmodifiableList(adaptationSets)

    /**
     * Returns the index of the first adaptation set of a given type, or {@link C#INDEX_UNSET} if no
     * adaptation set of the specified type exists.
     *
     * @param type An adaptation set type.
     * @return The index of the first adaptation set of the specified type, or {@link C#INDEX_UNSET}.
     */
    open fun getAdaptationSetIndex(type: Int): Int {
        val adaptationCount = adaptationSets.size
        for (i in 0 until adaptationCount) {
            if (adaptationSets[i].type == type) {
                return i
            }
        }
        return C.INDEX_UNSET
    }
}
