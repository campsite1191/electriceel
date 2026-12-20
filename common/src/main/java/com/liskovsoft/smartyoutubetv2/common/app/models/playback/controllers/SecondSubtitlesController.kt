package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import android.content.Context
import android.util.Log
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.media3.common.util.Util
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleDecoderException
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.sharedutils.querystringparser.UrlQueryStringFactory
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.SecondSubtitles
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.SubtitleAligner
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.prefs.SecondSubtitlesData
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange
import com.liskovsoft.smartyoutubetv2.common.utils.ErrorMessages
import io.reactivex.disposables.Disposable
import java.io.IOException
import java.text.Collator
import java.util.ArrayList
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import java.util.regex.Pattern

/**
 * Second subtitles, in another language, shown under the subtitles the player shows (see SecondSubtitles, SecondSubtitlesData):
 * the video's own captions in that language, or YouTube's translation of the first subtitles into it. Not on live streams.
 */
class SecondSubtitlesController : BasePlayerController(), OnDataChange {
    private var mData: SecondSubtitlesData? = null
    private var mVideoId: String? = null

    // Of mVideoId, as the player has them
    @Nullable
    private var mSubtitles: List<MediaSubtitle>? = null
    private var mIsLive = false

    // Of mVideoId's formats: sent with the request, as the player's (see SecondSubtitles#load)
    @Nullable
    private var mVisitorCookie: String? = null

    // The subtitles the player shows, as their track names them (see Format#language), null when not known
    @Nullable
    private var mFirstLanguage: String? = null

    // Of the second subtitles shown or loading: the first's language and theirs. Null for none.
    @Nullable
    private var mKey: String? = null

    // Of mKey, null till loaded
    @Nullable
    private var mLoaded: Subtitle? = null
    private var mLoadAction: Disposable? = null

    /**
     * A language the second subtitles can be shown in
     */
    class Language internal constructor(
        /**
         * YouTube's code, e.g. "de"
         */
        @JvmField
        @NonNull
        val code: String,
        /**
         * As YouTube names it, e.g. "German"
         */
        @JvmField
        @NonNull
        val name: String
    )

    /**
     * What the second subtitles are loaded from
     */
    @VisibleForTesting
    class Source private constructor(
        @JvmField val url: String,
        @JvmField val mimeType: String,
        /**
         * The first's file too, to put these in step with it: a translation of it (see SubtitleAligner#align), or the video's own
         * captions under a caption track (see SubtitleAligner#shift). Null otherwise.
         */
        @JvmField @Nullable val firstUrl: String?,
        @JvmField @Nullable val firstMimeType: String?,
        /**
         * The first are automatic captions, whose WebVTT cues roll (see SubtitleAligner#align)
         */
        @JvmField val isFirstRolling: Boolean,
        /**
         * The video's own captions: shifted into step with the first when they're off by one time, not paired by sentences
         */
        @JvmField val isOwn: Boolean
    ) {
        constructor(url: String, mimeType: String) : this(url, mimeType, null)

        constructor(url: String, mimeType: String, firstOfTranslation: MediaSubtitle?) : this(url, mimeType, firstOfTranslation, false)

        constructor(url: String, mimeType: String, first: MediaSubtitle?, isOwn: Boolean) : this(
            url,
            mimeType,
            first?.getBaseUrl(),
            first?.getMimeType(),
            first != null && TYPE_ASR == first.getType() && !isTranslation(first),
            isOwn
        )
    }

    override fun onInit() {
        mData = SecondSubtitlesData.instance(getContext())
        mData?.setOnChange(this)
    }

    /**
     * Call before the player opens the video, after the subtitles another client was asked for are in (see
     * SubtitlesLookupController#onFormatInfo)
     */
    fun onFormatInfo(video: Video, formatInfo: MediaItemFormatInfo) {
        if (!Helpers.equals(mVideoId, video.videoId)) {
            reset(video.videoId)
        }

        mSubtitles = formatInfo.getSubtitles()
        mIsLive = formatInfo.isLive()
        mVisitorCookie = formatInfo.getVisitorCookie()
        update(false)
    }

    override fun onNewVideo(item: Video?) {
        // Another video: the second subtitles of the one before aren't shown under its subtitles
        if (item == null || !Helpers.equals(item.videoId, mVideoId)) {
            reset(null)
        }
    }

    override fun onTrackChanged(track: FormatItem?) {
        // Not a metadata track (e.g. emsg), taken for a subtitle one (see ExoFormatItem#getType): it has no language
        if (track != null && track.type == FormatItem.TYPE_SUBTITLE && track.language != null) {
            mFirstLanguage = track.language
            update(false)
        }
    }

    override fun onEngineInitialized() {
        // A new player view
        apply()
    }

    override fun onDataChange() {
        // Picked again after they failed to load: loaded again
        update(true)
    }

    /**
     * The languages the video's second subtitles can be in, by name
     */
    fun getLanguages(): List<Language> = listLanguages(mSubtitles)

    private fun reset(@Nullable videoId: String?) {
        RxHelper.disposeActions(mLoadAction)
        mVideoId = videoId
        mSubtitles = null
        mIsLive = false
        mVisitorCookie = null
        mFirstLanguage = null
        mKey = null
        mLoaded = null
        apply()
    }

    /**
     * @param retry second subtitles that failed to load are loaded again
     */
    private fun update(retry: Boolean) {
        val language = mData?.language
        val source = if (mIsLive) null else findSource(mSubtitles, mFirstLanguage, language)

        if (source == null) {
            if (mKey != null) {
                RxHelper.disposeActions(mLoadAction)
                mKey = null
                mLoaded = null
                apply()
            }

            return
        }

        // The video's loaded again (e.g. the error fixer's reload): the second subtitles are the same, with other URLs
        val key = mFirstLanguage + "|" + language

        if (key == mKey && (mLoaded != null || RxHelper.isAnyActionRunning(mLoadAction) || !retry)) {
            return
        }

        RxHelper.disposeActions(mLoadAction)

        // Not under other first subtitles than theirs
        if (key != mKey && mLoaded != null) {
            mLoaded = null
            apply()
        }

        mKey = key
        val videoId = mVideoId
        val visitorCookie = mVisitorCookie
        val context = getContext()

        mLoadAction = RxHelper.fromCallable { load(source, visitorCookie) }
            .subscribe(
                { subtitle ->
                    Log.d(TAG, String.format("%s: %s second subtitle events", videoId, subtitle.eventTimeCount))
                    mLoaded = subtitle
                    apply()
                },
                { error ->
                    // E.g. "HTTP 429 (www.youtube.com)": YouTube's rate limit of translated subtitles
                    val reason = ErrorMessages.describe(error)
                    Log.e(TAG, String.format("%s: can't load the second subtitles: %s", videoId, reason))

                    if (context != null) {
                        MessageHelpers.showMessage(context, context.getString(R.string.second_subtitles_failed, reason))
                    }
                }
            )
    }

    private fun apply() {
        val player: PlaybackView = getPlayer() ?: return

        player.setSecondSubtitles(mLoaded)
    }

    companion object {
        private val TAG = SecondSubtitlesController::class.java.simpleName
        private const val TYPE_ASR = "asr" // automatic speech recognition

        // YouTube translates a caption track's file into the language of this parameter (see TranslatedCaptionTrack)
        private const val PARAM_TRANSLATED = "tlang"

        // The caption track's own language
        private const val PARAM_LANGUAGE = "lang"

        // E.g. " (auto-generated)" after the language of automatic captions
        private val AUTO_PATTERN = Pattern.compile(" \\(.*\\)$")

        // After the name of automatic captions and translations (see TranslatedCaptionTrack#TRANSLATE_MARKER)
        private const val MARKER = "*"

        /**
         * The second subtitles, a translation put in step with the first, or the video's own shifted into step when they're off by one
         * time (see SubtitleAligner). Ones that can't be, or whose first can't be loaded, as they came.
         */
        private fun load(source: Source, @Nullable visitorCookie: String?): Subtitle {
            val second = SecondSubtitles.load(source.url, source.mimeType, visitorCookie)

            if (source.firstUrl == null || source.firstMimeType == null) {
                return second
            }

            try {
                val first = SecondSubtitles.load(source.firstUrl, source.firstMimeType, visitorCookie)
                val inStep = if (source.isOwn) SubtitleAligner.shift(first, second, source.isFirstRolling)
                             else SubtitleAligner.align(first, second, source.isFirstRolling)

                if (inStep != null) {
                    return inStep
                }

                Log.d(
                    TAG,
                    if (source.isOwn) "The video's own second subtitles aren't off from the first by one time: shown as they came"
                    else "The translation can't be put in step with the first subtitles: shown as it came"
                )
            } catch (e: IOException) {
                Log.e(TAG, String.format("Can't load the first subtitles to put the second in step with them: %s", ErrorMessages.describe(e)))
            } catch (e: SubtitleDecoderException) {
                Log.e(TAG, String.format("Can't load the first subtitles to put the second in step with them: %s", ErrorMessages.describe(e)))
            }

            return second
        }

        /**
         * Where the second subtitles in the language are loaded from, null for none
         *
         * @param firstLanguage the subtitles the player shows, as their track names them (see Format#language)
         * @param language YouTube's code of the second subtitles' language, null when off
         */
        @VisibleForTesting
        @Nullable
        @JvmStatic
        fun findSource(
            @Nullable subtitles: List<MediaSubtitle>?,
            @Nullable firstLanguage: String?,
            @Nullable language: String?
        ): Source? {
            if (subtitles == null || firstLanguage == null || language == null) {
                return null
            }

            val first = findFirst(subtitles, firstLanguage)
            val firstUrl = first?.getBaseUrl()

            // Shown already
            if (first == null || firstUrl == null || isSameLanguage(first.getLanguageCode(), language)) {
                return null
            }

            // The video's own in that language: written by people, not translated. Shifted into step with a first caption track when
            // they're off by one time (measured under people's captions only, see SubtitleAligner#shift).
            for (subtitle in subtitles) {
                val subtitleUrl = subtitle.getBaseUrl()
                if (subtitle !== first && subtitleUrl != null && !isTranslation(subtitle) && TYPE_ASR != subtitle.getType()
                    && language.equals(subtitle.getLanguageCode(), ignoreCase = true)
                ) {
                    val isCaptionTrack = TYPE_ASR != first.getType() && !isTranslation(first)
                    return Source(subtitleUrl, subtitle.getMimeType(), if (isCaptionTrack) first else null, true)
                }
            }

            // The first's translation: its times, put in step with its lines (see SubtitleAligner)
            if (first.isTranslatable()) {
                val url = translate(firstUrl, language)
                // The original under its translation: as it was made, not a translation
                return Source(url, first.getMimeType(), if (url.contains(PARAM_TRANSLATED + "=")) first else null)
            }

            // Any other in that language, e.g. the translation of the automatic captions
            for (subtitle in subtitles) {
                val subtitleUrl = subtitle.getBaseUrl()
                if (subtitle !== first && subtitleUrl != null && language.equals(subtitle.getLanguageCode(), ignoreCase = true)) {
                    // Put in step only with the first it's a translation of: one of the automatic captions has other sentences
                    return Source(subtitleUrl, subtitle.getMimeType(), if (isTranslationOf(subtitle, first)) first else null)
                }
            }

            return null
        }

        /**
         * The languages of the subtitles, each once, by name: the translations' and those of the video's own captions. A translation's
         * name is the language's alone (e.g. "German"), a caption track's may say more (e.g. "English (United Kingdom)"). Automatic
         * captions only for a language none of the others is in: an auto-dubbed video has them for each dub (e.g. de-DE beside the
         * translation's de, both "German").
         */
        @VisibleForTesting
        @JvmStatic
        fun listLanguages(@Nullable subtitles: List<MediaSubtitle>?): List<Language> {
            if (subtitles == null) {
                return emptyList()
            }

            val languages = LinkedHashMap<String, Language>()
            val automatic = ArrayList<MediaSubtitle>()

            for (subtitle in subtitles) {
                if (TYPE_ASR == subtitle.getType() && !isTranslation(subtitle)) {
                    automatic.add(subtitle)
                } else {
                    addLanguage(languages, subtitle)
                }
            }

            for (subtitle in automatic) {
                val code = subtitle.getLanguageCode()

                if (code != null && !containsMainLanguage(languages, code)) {
                    addLanguage(languages, subtitle)
                }
            }

            val result = ArrayList(languages.values)
            val collator = Collator.getInstance()
            Collections.sort(result) { language1, language2 -> collator.compare(language1.name, language2.name) }

            return result
        }

        /**
         * A translation's name over a caption track's
         */
        private fun addLanguage(languages: MutableMap<String, Language>, subtitle: MediaSubtitle) {
            val code = subtitle.getLanguageCode() ?: return
            val name = getName(subtitle) ?: return

            if (code.isEmpty() || name.isEmpty()) {
                return
            }

            val key = code.lowercase(Locale.ROOT)

            if (!languages.containsKey(key) || isTranslation(subtitle)) {
                languages[key] = Language(code, name)
            }
        }

        private fun containsMainLanguage(languages: Map<String, Language>, code: String): Boolean {
            for (language in languages.values) {
                if (mainLanguageOf(language.code) == mainLanguageOf(code)) {
                    return true
                }
            }

            return false
        }

        /**
         * E.g. "de" of "de-DE"
         */
        private fun mainLanguageOf(code: String): String =
            code.replace('_', '-').lowercase(Locale.ROOT).split("-")[0]

        /**
         * The one the player shows: its track has its name (see YouTubeMPDBuilder, SabrManifestBuilder)
         */
        @Nullable
        private fun findFirst(subtitles: List<MediaSubtitle>, firstLanguage: String): MediaSubtitle? {
            for (subtitle in subtitles) {
                val name = subtitle.getName() ?: subtitle.getLanguageCode() ?: continue

                if (firstLanguage == Util.normalizeLanguageCode(name)) {
                    return subtitle
                }
            }

            return null
        }

        /**
         * The track's file translated into the language. Not into its own language: that's a mess (see
         * TranslatedCaptionTrack#getBaseUrl), it's the file itself.
         */
        private fun translate(url: String, language: String): String {
            val query = UrlQueryStringFactory.parse(url)
            val ownLanguage = query.get(PARAM_LANGUAGE)
            query.remove(PARAM_TRANSLATED)

            if (!isSameLanguage(ownLanguage, language)) {
                query.set(PARAM_TRANSLATED, language)
            }

            return query.toString()
        }

        /**
         * A translation of the first's file (see TranslatedCaptionTrack#getBaseUrl)
         */
        private fun isTranslationOf(subtitle: MediaSubtitle, first: MediaSubtitle): Boolean {
            val url = subtitle.getBaseUrl()
            val firstUrl = first.getBaseUrl()
            return url != null && firstUrl != null && url.startsWith(firstUrl + "&" + PARAM_TRANSLATED + "=")
        }

        private fun isTranslation(subtitle: MediaSubtitle): Boolean {
            val url = subtitle.getBaseUrl()
            return url != null && url.contains(PARAM_TRANSLATED + "=")
        }

        /**
         * The language without the marker of automatic captions and translations, or " (auto-generated)"
         */
        @Nullable
        private fun getName(subtitle: MediaSubtitle): String? {
            var name = subtitle.getName() ?: return null

            if (name.endsWith(MARKER)) {
                name = name.substring(0, name.length - MARKER.length)
            }

            if (TYPE_ASR == subtitle.getType() && !isTranslation(subtitle)) {
                name = AUTO_PATTERN.matcher(name).replaceFirst("")
            }

            return name.trim()
        }

        /**
         * E.g. "en" and "en-GB" are, "zh-Hans" and "zh-Hant" aren't
         */
        @VisibleForTesting
        @JvmStatic
        fun isSameLanguage(@Nullable language1: String?, @Nullable language2: String?): Boolean {
            if (language1 == null || language2 == null) {
                return false
            }

            val tag1 = language1.replace('_', '-').lowercase(Locale.ROOT)
            val tag2 = language2.replace('_', '-').lowercase(Locale.ROOT)

            if (tag1 == tag2) {
                return true
            }

            val main1 = mainLanguageOf(tag1)
            val main2 = mainLanguageOf(tag2)

            return main1 == main2 && (tag1 == main1 || tag2 == main2)
        }
    }
}
