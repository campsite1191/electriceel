package com.campsite1191.cove.media.youtubeapi.videoinfo

import androidx.annotation.NonNull
import androidx.test.platform.app.InstrumentationRegistry
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.formatbuilders.utils.MediaFormatUtils
import com.campsite1191.cove.media.youtubeapi.innertube.initialresponse.InitialResponseService
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoApi
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoApiHelper
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfoReel
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoUrlHolder
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.VideoFormat
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import retrofit2.Call

abstract class BaseVideoInfoApiTest {
    private lateinit var mService: VideoInfoApi
    private lateinit var mAppService: AppService

    protected fun initBase() {
        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        mService = RetrofitHelper.create(VideoInfoApi::class.java)
        mAppService = AppService.instance
    }

    protected fun testThatLiveVideoContainsSpecificFields(result: VideoInfo) {
        assertNotNull("Result not null", result)
        // assertNotNull("Contains dash url", result.getDashManifestUrl());
        // V2 doesn't contains legacy hls urls
        // assertNotNull("Contains hls url", result.getHlsManifestUrl());

        testThatVideoInfoContainsRequiredFields(result)
    }

    protected fun testThatVideoWithCaptionsContainsRequiredFields(result: VideoInfo) {
        assertNotNull("Result not null", result)
        val captionTracks = result.captionTracksProp
        assertNotNull("Contains captions", captionTracks)
        val track = captionTracks!![0]

        assertNotNull("Contains name", track.nameProp)
        assertNotNull("Contains base url", track.baseUrlProp)
        assertNotNull("Contains vss id", track.vssIdProp)
        assertNotNull("Contains lang", track.languageCodeProp)
        assertNotNull("Contains mime type", track.mimeTypeValue)
        assertNotNull("Contains codecs", track.codecsValue)

        assertTrue("Subtitle url exists", TestHelpers.urlExists(track.baseUrlProp))

        testThatNonLiveVideoInfoContainsRequiredFields(result)
    }

    protected fun testThatNonLiveVideoInfoContainsRequiredFields(result: VideoInfo) {
        val formats = result.adaptiveFormatsProp!!
        assertNotNull("Contains range", formats[0].indexRangeProp)

        testThatVideoInfoContainsRequiredFields(result)
    }

    protected fun testThatVideoInfoContainsRequiredFields(result: VideoInfo) {
        assertNotNull("Result not null", result)
        // assertFalse("Video available externally", result.isEmbedRestricted());
        val formats = result.adaptiveFormatsProp!!
        assertTrue("Formats not empty", formats.size > 0)
        assertTrue("Contains fps", formats[0].fpsValue != 0)
        assertTrue("Contains bitrate", formats[0].bitrateValue != 0)
        assertNotNull("Contains tracking url", result.videoStatsWatchTimeUrl)
        assertNotNull("Contains video details", result.videoDetailsProp)
        assertNotNull("Contains event id", result.eventId)
        assertNotNull("Contains vm tracking param", result.visitorMonitoringData)
    }

    protected fun getVideoInfo(client: AppClient, videoId: String): VideoInfo {
        if (client == AppClient.INITIAL) {
            return InitialResponseService.getVideoInfo(videoId, client.isAuthSupported)!!
        }

        if (client == AppClient.ANDROID_REEL) {
            val wrapper: Call<VideoInfoReel> = mService.getVideoInfoReel(
                VideoInfoApiHelper.getVideoInfoQuery(client, videoId, null),
                mAppService.visitorDataProp,
                client.userAgent,
                client.innerTubeName,
                client.clientVersion
            )
            return RetrofitHelper.get(wrapper, client.isAuthSupported)!!.videoInfo!!
        }

        val wrapper: Call<VideoInfo> = mService.getVideoInfo(
            VideoInfoApiHelper.getVideoInfoQuery(client, videoId, null),
            mAppService.visitorDataProp,
            client.userAgent,
            client.innerTubeName,
            client.clientVersion
        )
        return RetrofitHelper.get(wrapper, client.isAuthSupported)!!
    }

    protected fun getVideoInfo(videoId: String): VideoInfo? {
        var result: VideoInfo? = null

        for (client in AppClient.entries) {
            result = getVideoInfo(client, videoId)

            // TODO: tv clients are fully broken because of '-tcl' player
            if (result != null && !result.isUnplayable() && !client.isTVClient) {
                break
            }
        }

        return result
    }

    @NonNull
    protected fun getSmallestAudio(videoInfo: VideoInfo): AdaptiveVideoFormat {
        val format = videoInfo.adaptiveFormatsProp?.firstOrNull { item ->
            MediaFormatUtils.isAudio(item.mimeTypeValue)
        }!! // smallest format

        format.urlHolder.updateSignature(mAppService.extractSig(format.urlHolder.signatureParam))
        format.urlHolder.updateNParam(mAppService.extractNSig(format.urlHolder.nParam))

        return format
    }

    protected fun decipherFormats(videoInfo: VideoInfo) {
        val adaptiveFormats: List<out VideoFormat>? = videoInfo.adaptiveFormatsProp
        val regularFormats: List<out VideoFormat>? = videoInfo.regularFormats

        val urlHolders = ArrayList<VideoUrlHolder>()
        if (adaptiveFormats != null) {
            for (videoFormat in adaptiveFormats) {
                urlHolders.add(videoFormat.urlHolder)
            }
        }
        if (regularFormats != null) {
            for (videoFormat in regularFormats) {
                urlHolders.add(videoFormat.urlHolder)
            }
        }
        urlHolders.add(videoInfo.urlHolder)

        decipherFormats(urlHolders)
    }

    private fun decipherFormats(urlHolders: List<VideoUrlHolder>?) {
        if (urlHolders == null) {
            return
        }

        val sParams = extractSParams(urlHolders)
        val signatures = mAppService.extractSig(sParams)
        applySignatures(urlHolders, signatures)

        val nParams = extractNParams(urlHolders)
        val nSignatures = mAppService.extractNSig(nParams)
        applyNSignatures(urlHolders, nSignatures)
    }

    private companion object {
        private fun extractSParams(urlHolders: List<VideoUrlHolder>): List<String?> {
            val result = ArrayList<String?>()

            for (urlHolder in urlHolders) {
                result.add(urlHolder.signatureParam)
            }

            return result
        }

        private fun applySignatures(urlHolders: List<VideoUrlHolder>, signatures: List<String?>?) {
            if (signatures == null) {
                return
            }

            if (signatures.size != urlHolders.size) {
                throw IllegalStateException("Sizes of urlHolders and signatures should match!")
            }

            for (i in urlHolders.indices) {
                urlHolders[i].updateSignature(signatures[i])
            }
        }

        private fun extractNParams(urlHolders: List<VideoUrlHolder>): List<String?> {
            val result = ArrayList<String?>()

            for (urlHolder in urlHolders) {
                result.add(urlHolder.nParam)
                // All throttled strings has same values
            }

            return result
        }

        private fun applyNSignatures(urlHolders: List<VideoUrlHolder>, nSignatures: List<String?>?) {
            if (nSignatures == null || nSignatures.isEmpty()) {
                return
            }

            // All throttled strings has same values
            val sameSize = nSignatures.size == urlHolders.size

            for (i in urlHolders.indices) {
                urlHolders[i].updateNParam(nSignatures[if (sameSize) i else 0])
            }
        }
    }
}
