package com.campsite1191.cove.media.youtubeapi.block

import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.youtubeapi.block.data.HashedSegmentList
import com.campsite1191.cove.media.youtubeapi.block.data.SegmentList
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import retrofit2.Call

class SponsorBlockService private constructor() {
    private val sponsorBlockApi: SponsorBlockApi = RetrofitHelper.create(SponsorBlockApi::class.java)

    fun getSegmentList(videoId: String?): SegmentList? = getSegmentList(videoId, null)

    /**
     * Asks by the hash of the video id (its first 4 hex chars), so the server isn't told which video is watched, and keeps
     * the answer of this video only.
     */
    fun getSegmentList(videoId: String?, categories: Set<String>?): SegmentList? {
        val videoIdHash = sha256Hex(requireNotNull(videoId))
        val hashPrefix = videoIdHash.substring(0, 4)
        val categoriesJsonArray =
            if (categories != null && categories.isNotEmpty()) ServiceHelper.toJsonArrayString(categories) else null

        val wrapper: Call<HashedSegmentList> = if (isAltServerEnabled()) {
            if (categoriesJsonArray != null) {
                sponsorBlockApi.getSegments2(hashPrefix, categoriesJsonArray)
            } else {
                sponsorBlockApi.getSegments2(hashPrefix)
            }
        } else {
            if (categoriesJsonArray != null) {
                sponsorBlockApi.getSegments(hashPrefix, categoriesJsonArray)
            } else {
                sponsorBlockApi.getSegments(hashPrefix)
            }
        }

        val hashedSegmentList: HashedSegmentList? = RetrofitHelper.get(wrapper)
        val entries = hashedSegmentList?.entriesValue

        if (entries != null) {
            for (entry in entries) {
                if (videoIdHash == entry.videoIdProp) {
                    return SegmentList.from(entry.segmentsProp)
                }
            }
        }

        return null
    }

    private fun isAltServerEnabled(): Boolean {
        if (!GlobalPreferencesEntryPoint.isInitialized()) {
            return false
        }

        return GlobalPreferencesEntryPoint.from(GlobalPreferencesEntryPoint.context()).contentBlockAltServerEnabled
    }

    companion object {
        private var singleton: SponsorBlockService? = null

        val instance: SponsorBlockService
            get() {

                if (singleton == null) {
                    singleton = SponsorBlockService()
                }

                return requireNotNull(singleton)
                    }

        private fun sha256Hex(value: String): String {
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                val hash = digest.digest(value.toByteArray(StandardCharsets.UTF_8))
                val hex = StringBuilder(hash.size * 2)

                for (b in hash) {
                    hex.append(String.format("%02x", b))
                }

                return hex.toString()
            } catch (e: NoSuchAlgorithmException) {
                throw IllegalStateException(e) // every JVM has SHA-256
            }
        }
    }
}
