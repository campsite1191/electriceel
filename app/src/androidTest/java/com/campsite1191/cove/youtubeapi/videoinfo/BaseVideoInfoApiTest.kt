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
        mAppService = AppService.instance()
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
        val captionTracks = result.getCaptionTracks()
        assertNotNull("Contains captions", captionTracks)
        val track = captionTracks!![0]

        assertNotNull("Contains name", track.getName())
        assertNotNull("Contains base url", track.getBaseUrl())
        assertNotNull("Contains vss id", track.getVssId())
        assertNotNull("Contains lang", track.getLanguageCode())
        assertNotNull("Contains mime type", track.getMimeType())
        assertNotNull("Contains codecs", track.getCodecs())

        assertTrue("Subtitle url exists", TestHelpers.urlExists(track.getBaseUrl()))

        testThatNonLiveVideoInfoContainsRequiredFields(result)
    }

    protected fun testThatNonLiveVideoInfoContainsRequiredFields(result: VideoInfo) {
        val formats = result.getAdaptiveFormats()!!
        assertNotNull("Contains range", formats[0].getIndexRange())

        testThatVideoInfoContainsRequiredFields(result)
    }

    protected fun testThatVideoInfoContainsRequiredFields(result: VideoInfo) {
        assertNotNull("Result not null", result)
        // assertFalse("Video available externally", result.isEmbedRestricted());
        val formats = result.getAdaptiveFormats()!!
        assertTrue("Formats not empty", formats.size > 0)
        assertTrue("Contains fps", formats[0].getFps() != 0)
        assertTrue("Contains bitrate", formats[0].getBitrate() != 0)
        assertNotNull("Contains tracking url", result.getVideoStatsWatchTimeUrl())
        assertNotNull("Contains video details", result.getVideoDetails())
        assertNotNull("Contains event id", result.getEventId())
        assertNotNull("Contains vm tracking param", result.getVisitorMonitoringData())
    }

    protected fun getVideoInfo(client: AppClient, videoId: String): VideoInfo {
        if (client == AppClient.INITIAL) {
            return InitialResponseService.getVideoInfo(videoId, client.isAuthSupported)!!
        }

        if (client == AppClient.ANDROID_REEL) {
            val wrapper: Call<VideoInfoReel> = mService.getVideoInfoReel(
                VideoInfoApiHelper.getVideoInfoQuery(client, videoId, null),
                mAppService.getVisitorData(),
                client.userAgent,
                client.innerTubeName,
                client.clientVersion
            )
            return RetrofitHelper.get(wrapper, client.isAuthSupported)!!.getVideoInfo()!!
        }

        val wrapper: Call<VideoInfo> = mService.getVideoInfo(
            VideoInfoApiHelper.getVideoInfoQuery(client, videoId, null),
            mAppService.getVisitorData(),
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
        val format = videoInfo.getAdaptiveFormats()?.firstOrNull { item ->
            MediaFormatUtils.isAudio(item.getMimeType())
        }!! // smallest format

        format.getUrlHolder().setSignature(mAppService.extractSig(format.getUrlHolder().getSParam()))
        format.getUrlHolder().setNParam(mAppService.extractNSig(format.getUrlHolder().getNParam()))

        return format
    }

    protected fun decipherFormats(videoInfo: VideoInfo) {
        val adaptiveFormats: List<out VideoFormat>? = videoInfo.getAdaptiveFormats()
        val regularFormats: List<out VideoFormat>? = videoInfo.getRegularFormats()

        val urlHolders = ArrayList<VideoUrlHolder>()
        if (adaptiveFormats != null) {
            for (videoFormat in adaptiveFormats) {
                urlHolders.add(videoFormat.getUrlHolder())
            }
        }
        if (regularFormats != null) {
            for (videoFormat in regularFormats) {
                urlHolders.add(videoFormat.getUrlHolder())
            }
        }
        urlHolders.add(videoInfo.getUrlHolder())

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
                result.add(urlHolder.getSParam())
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
                urlHolders[i].setSignature(signatures[i])
            }
        }

        private fun extractNParams(urlHolders: List<VideoUrlHolder>): List<String?> {
            val result = ArrayList<String?>()

            for (urlHolder in urlHolders) {
                result.add(urlHolder.getNParam())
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
                urlHolders[i].setNParam(nSignatures[if (sameSize) i else 0])
            }
        }
    }
}
