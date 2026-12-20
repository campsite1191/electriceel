/*
 * Copyright (C) 2016 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.campsite1191.cove.smartyoutubetv2.sabr.manifest

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Format
import com.campsite1191.cove.smartyoutubetv2.sabr.SabrSegmentIndex
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SegmentBase.MultiSegmentBase
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SegmentBase.SingleSegmentBase

/**
 * A SABR representation.
 */
abstract class Representation protected constructor(
    /**
     * Identifies the revision of the media contained within the representation. If the media can
     * change over time (e.g. as a result of it being re-encoded), then this identifier can be set to
     * uniquely identify the revision of the media. The timestamp at which the media was encoded is
     * often a suitable.
     */
    @JvmField val revisionId: Long,
    /**
     * The format of the representation.
     */
    @JvmField val format: Format,
    /**
     * The base URL of the representation.
     */
    @JvmField val baseUrl: String,
    segmentBase: SegmentBase
) {
    /**
     * The offset of the presentation timestamps in the media stream relative to media time.
     */
    @JvmField
    val presentationTimeOffsetUs: Long
    private val initializationUri: RangedUri?

    init {
        initializationUri = segmentBase.getInitialization(this)
        presentationTimeOffsetUs = segmentBase.getPresentationTimeOffsetUs()
    }

    /**
     * Returns a [RangedUri] defining the location of the representation's initialization data,
     * or null if no initialization data exists.
     */
    fun getInitializationUri(): RangedUri? {
        return initializationUri
    }

    /**
     * Returns a [RangedUri] defining the location of the representation's segment index, or
     * null if the representation provides an index directly.
     */
    abstract fun getIndexUri(): RangedUri?

    /**
     * Returns an index if the representation provides one directly, or null otherwise.
     */
    abstract fun getIndex(): SabrSegmentIndex?

    /** Returns a cache key for the representation if set, or null. */
    abstract fun getCacheKey(): String?

    /**
     * A DASH representation consisting of a single segment.
     */
    class SingleSegmentRepresentation(
        revisionId: Long,
        format: Format,
        baseUrl: String,
        segmentBase: SingleSegmentBase,
        private val cacheKey: String?,
        /**
         * The content length, or [C.LENGTH_UNSET] if unknown.
         */
        @JvmField val contentLength: Long
    ) : Representation(revisionId, format, baseUrl, segmentBase) {
        /**
         * The uri of the single segment.
         */
        @JvmField
        val uri: Uri = Uri.parse(baseUrl)
        private val indexUri: RangedUri?
        private val segmentIndex: SingleSegmentIndex?

        init {
            indexUri = segmentBase.getIndex()
            // If we have an index uri then the index is defined externally, and we shouldn't return one
            // directly. If we don't, then we can't do better than an index defining a single segment.
            segmentIndex = if (indexUri != null) null else SingleSegmentIndex(RangedUri(null, 0, contentLength))
        }

        override fun getIndexUri(): RangedUri? {
            return indexUri
        }

        override fun getIndex(): SabrSegmentIndex? {
            return segmentIndex
        }

        override fun getCacheKey(): String? {
            return cacheKey
        }

        companion object {
            @JvmStatic
            fun newInstance(
                revisionId: Long,
                format: Format,
                uri: String,
                initializationStart: Long,
                initializationEnd: Long,
                indexStart: Long,
                indexEnd: Long,
                cacheKey: String?,
                contentLength: Long
            ): SingleSegmentRepresentation {
                val rangedUri = RangedUri(
                    null, initializationStart,
                    initializationEnd - initializationStart + 1
                )
                val segmentBase = SingleSegmentBase(
                    rangedUri, 1, 0, indexStart,
                    indexEnd - indexStart + 1
                )
                return SingleSegmentRepresentation(
                    revisionId, format, uri, segmentBase, cacheKey, contentLength
                )
            }
        }
    }

    /**
     * A DASH representation consisting of multiple segments.
     */
    class MultiSegmentRepresentation(
        revisionId: Long,
        format: Format,
        baseUrl: String,
        private val segmentBase: MultiSegmentBase
    ) : Representation(revisionId, format, baseUrl, segmentBase) {
        override fun getIndexUri(): RangedUri? {
            return null
        }

        override fun getIndex(): SabrSegmentIndex? {
            //return this
            return null
        }

        override fun getCacheKey(): String? {
            return null
        }
    }

    companion object {
        /**
         * A default value for [revisionId].
         */
        const val REVISION_ID_DEFAULT = -1L

        @JvmStatic
        fun newInstance(
            format: Format,
            baseUrl: String,
            segmentBase: SegmentBase
        ): Representation {
            return newInstance(REVISION_ID_DEFAULT, format, baseUrl, segmentBase, null)
        }

        @JvmStatic
        fun newInstance(
            revisionId: Long,
            format: Format,
            baseUrl: String,
            segmentBase: SegmentBase
        ): Representation {
            return newInstance(revisionId, format, baseUrl, segmentBase, null)
        }

        @JvmStatic
        fun newInstance(
            revisionId: Long,
            format: Format,
            baseUrl: String,
            segmentBase: SegmentBase,
            cacheKey: String?
        ): Representation {
            if (segmentBase is SingleSegmentBase) {
                return SingleSegmentRepresentation(
                    revisionId,
                    format,
                    baseUrl,
                    segmentBase,
                    cacheKey,
                    C.LENGTH_UNSET.toLong()
                )
            } else if (segmentBase is MultiSegmentBase) {
                return MultiSegmentRepresentation(
                    revisionId, format, baseUrl, segmentBase
                )
            } else {
                throw IllegalArgumentException(
                    "segmentBase must be of type SingleSegmentBase or " +
                            "MultiSegmentBase"
                )
            }
        }
    }
}
