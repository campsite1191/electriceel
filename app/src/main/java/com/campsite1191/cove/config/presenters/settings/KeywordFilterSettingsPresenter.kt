package com.campsite1191.cove.config.presenters.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.KeywordFilterData
import com.campsite1191.cove.manager.KeywordFilter
import com.campsite1191.cove.manager.CoveBaseActivity
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.KeywordWordsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.util.helpers.PermissionHelpers
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList

/**
 * The Keyword filtering menu of the Hide content setting. The keywords are picked from lists (the common ones, the words of a feed),
 * said or typed. The video context menu picks them from the title of the video.
 */
@Singleton
class KeywordFilterSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val filterData: KeywordFilterData,
    private val dialogPresenter: AppDialogPresenter,
    private val keywordWordsPresenter: KeywordWordsPresenter,
    // Lazy: Browse uses the video menu, which uses this presenter (see VideoMenuPresenter.appendHideKeywordsButton)
    private val browsePresenter: Lazy<BrowsePresenter>
) : BasePresenter<Void>(context) {

    /**
     * The titles of a feed, page by page
     */
    private class FeedTitles {
        val titles = mutableListOf<String>()
        var lastGroup: MediaGroup? = null
        var pageGroups = 0
        var pages = 0
    }

    fun show() {
        // The caller's context localizes the panel it opens (see BasePresenter.context)
        dialogPresenter.context = context
        dialogPresenter.showPanel(
            requireNotNull(context).getString(R.string.keyword_filtering),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@KeywordFilterSettingsPresenter.appendRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    fun appendRows(presenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()
        options.add(createMenuItem(R.string.keyword_filter_keywords, { showKeywords() }))
        options.add(createMenuItem(R.string.keyword_filter_common, { showCommonKeywords() }))
        options.add(createMenuItem(R.string.keyword_filter_feed_words, { showFeeds() }))
        options.add(createMenuItem(R.string.keyword_filter_voice, { startVoiceInput() }))
        options.add(createMenuItem(R.string.keyword_filter_type, { showKeywordEditor() }))

        val title = requireNotNull(context).getString(R.string.keyword_filtering)
        presenter.appendCheckedCategory(title, options)
    }

    /**
     * A checked word hides the videos with it in the title. It's checked already when it's a keyword.
     *
     * @param onFinish runs when the whole dialog closes
     */
    fun showWords(title: CharSequence, words: List<String>, onFinish: Runnable?) {
        // The caller's context localizes the dialog (see BasePresenter.context)
        dialogPresenter.context = context

        val options = mutableListOf<OptionItem>()

        for (word in words) {
            options.add(
                UiOptionItem.from(
                    word,
                    { option ->
                        if (option.isSelected()) {
                            filterData.addKeyword(word)
                        } else {
                            filterData.removeKeyword(word)
                        }
                    },
                    filterData.containsKeyword(word)
                )
            )
        }

        dialogPresenter.appendCheckedCategory(title, options)
        dialogPresenter.showDialog(title, onFinish)
    }

    /**
     * Over the Keyword filtering menu, so Back goes there. The menu opens again when the settings were closed (e.g. for the mic prompt).
     */
    private fun showOverMenu(showList: Runnable) {
        dialogPresenter.context = context

        if (dialogPresenter.isDialogShown()) {
            showList.run()
            return
        }

        // Before the menu is shown: a dialog that's still there shows it right away.
        // Posted: the menu is added to the stack first.
        dialogPresenter.updateOnStart({ Utils.post(showList) })
        show()
    }

    private fun createMenuItem(titleResId: Int, onSelect: Runnable): OptionItem {
        val item: OptionItem = UiOptionItem.from(requireNotNull(context).getString(titleResId)) { onSelect.run() }
        item.updateMenu(true)
        return item
    }

    /**
     * Unchecking removes a keyword. It stays in the list until the list is opened again, so it can be checked back.
     */
    private fun showKeywords() {
        if (filterData.isEmpty) {
            MessageHelpers.showMessage(context, R.string.keyword_filter_no_keywords)
            return
        }

        showWords(requireNotNull(context).getString(R.string.keyword_filter_keywords), filterData.keywords, null)
    }

    private fun showCommonKeywords() {
        showWords(requireNotNull(context).getString(R.string.keyword_filter_common), KeywordFilter.COMMON_KEYWORDS.toList(), null)
    }

    /**
     * Over the settings, so they stay on the Keyword filtering menu. A keyword can be a few words, e.g. "funny cats", and a comma
     * starts another one: "funny cats, asmr" is two (see KeywordFilter.splitKeywords).
     */
    private fun showKeywordEditor() {
        // The dialog's own activity: the keyboard dialog opens behind the settings otherwise
        dialogPresenter.context = context
        val context: Context = requireNotNull(dialogPresenter.context)

        SimpleEditDialog.showList(
            context,
            context.getString(R.string.keyword_filter_type),
            context.getString(R.string.keyword_filter_type_hint),
            null
        ) { newValue ->
            val keywords: List<String> = KeywordFilter.splitKeywords(newValue)

            if (keywords.isEmpty()) {
                MessageHelpers.showMessage(context, R.string.keyword_filter_no_word)
                return@showList false
            }

            filterData.addKeywords(keywords)
            MessageHelpers.showMessage(context, getHidingMessage(context, keywords))
            true
        }
    }

    private fun showFeeds() {
        val feeds: List<BrowseSection> = browsePresenter.get().also { it.context = context }.videoSections

        if (feeds.isEmpty()) {
            MessageHelpers.showMessage(context, R.string.keyword_filter_no_feeds)
            return
        }

        dialogPresenter.context = context

        val options = mutableListOf<OptionItem>()

        for (feed in feeds) {
            val item: OptionItem = UiOptionItem.from(feed.title) { loadFeedWords(feed) }
            item.updateMenu(true)
            options.add(item)
        }

        val title = requireNotNull(context).getString(R.string.keyword_filter_feed_words)
        dialogPresenter.appendCheckedCategory(title, options)
        dialogPresenter.showDialog(title)
    }

    private fun loadFeedWords(feed: BrowseSection) {
        val content: Flow<List<MediaGroup>>? = browsePresenter.get().also { it.context = context }.getSectionContentObserve(feed.id)

        if (content == null) {
            return
        }

        Coroutines.disposeActions(feedAction)
        MessageHelpers.showMessage(context, requireNotNull(context).getString(R.string.keyword_filter_feed_loading, feed.title))
        loadFeedPage(feed, content, FeedTitles())
    }

    private fun loadFeedPage(feed: BrowseSection, page: Flow<List<MediaGroup>>, feedTitles: FeedTitles) {
        feedTitles.pages++
        feedTitles.pageGroups = 0

        // Rows come in parts
        feedAction = Coroutines.execute(
            page,
            { groups -> addFeedTitles(groups, feedTitles) },
            { error ->
                Log.e(TAG, String.format("Can't load the feed %s: %s", feed.title, requireNotNull(error).message))

                if (feedTitles.titles.isEmpty()) {
                    MessageHelpers.showLongMessage(context, ErrorMessages.describe(error))
                } else {
                    showFeedWords(feed, feedTitles.titles)
                }
            },
            { onFeedPageLoaded(feed, feedTitles) }
        )
    }

    private fun onFeedPageLoaded(feed: BrowseSection, feedTitles: FeedTitles) {
        val grid: MediaGroup? = if (feedTitles.pageGroups == 1) feedTitles.lastGroup else null

        if (grid != null && grid.nextPageKey != null && feedTitles.titles.size < FEED_MIN_VIDEOS && feedTitles.pages < FEED_MAX_PAGES) {
            loadFeedPage(feed, contentService.continueGroupObserve(grid).map { listOf(it) }, feedTitles)
            return
        }

        showFeedWords(feed, feedTitles.titles)
    }

    private fun showFeedWords(feed: BrowseSection, titles: List<String>) {
        // Closed while loading
        if (!dialogPresenter.also { it.context = context }.isDialogShown()) {
            return
        }

        val words: List<String> = KeywordFilter.getUniqueWords(titles)

        if (words.isEmpty()) {
            MessageHelpers.showMessage(context, requireNotNull(context).getString(R.string.keyword_filter_feed_empty, feed.title))
            return
        }

        // The whole screen: a feed has too many words for the settings panel
        keywordWordsPresenter.also { it.context = context }.show(
            requireNotNull(context).getString(R.string.keyword_filter_feed_words_title, feed.title),
            words,
            { showOverMenu({ showFeeds() }) } // Back to the feeds
        )
    }

    /**
     * The mic is asked for the first time. The settings close for the prompt and open again on the Keyword filtering menu.
     */
    private fun startVoiceInput() {
        val context = requireNotNull(context)

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            MessageHelpers.showLongMessage(context, R.string.keyword_filter_voice_unavailable)
            return
        }

        if (PermissionHelpers.hasMicPermissions(context)) {
            startListening()
            return
        }

        if (context !is CoveBaseActivity) {
            return
        }

        val activity: CoveBaseActivity = context

        // The prompt opens behind the settings otherwise
        dialogPresenter.also { it.context = context }.closeDialog()

        activity.addOnPermissions { requestCode, _, grantResults ->
            if (requestCode != PermissionHelpers.REQUEST_MIC) {
                return@addOnPermissions
            }

            show()

            if (grantResults.size >= 1 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startListening()
            }
        }
        PermissionHelpers.verifyMicPermissions(activity)
    }

    private fun startListening() {
        val context = requireNotNull(context)

        destroyRecognizer()

        recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        requireNotNull(recognizer).setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                MessageHelpers.showMessage(context, R.string.keyword_filter_voice_listening)
            }

            override fun onResults(results: Bundle?) {
                destroyRecognizer()
                onVoiceResults(if (results != null) results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) else null)
            }

            override fun onError(error: Int) {
                destroyRecognizer()
                Log.e(TAG, String.format("Voice input error: %s", error))

                if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    MessageHelpers.showMessage(context, R.string.keyword_filter_voice_no_match)
                } else {
                    MessageHelpers.showLongMessage(context, context.getString(R.string.keyword_filter_voice_error, error))
                }
            }

            override fun onBeginningOfSpeech() {
                // NOP
            }

            override fun onRmsChanged(rmsdB: Float) {
                // NOP
            }

            override fun onBufferReceived(buffer: ByteArray?) {
                // NOP
            }

            override fun onEndOfSpeech() {
                // NOP
            }

            override fun onPartialResults(partialResults: Bundle?) {
                // NOP
            }

            override fun onEvent(eventType: Int, params: Bundle?) {
                // NOP
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, VOICE_MAX_RESULTS)
        intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        requireNotNull(recognizer).startListening(intent)
    }

    /**
     * The best guess is added right away. The others are there to check instead when it's misheard.
     * All the words said are one keyword, e.g. "funny cats".
     */
    private fun onVoiceResults(results: List<String>?) {
        val keywords = LinkedHashSet<String>()

        if (results != null) {
            for (result in results) {
                val keyword = KeywordFilter.normalize(result)

                if (keyword != null) {
                    keywords.add(keyword)
                }
            }
        }

        if (keywords.isEmpty()) {
            MessageHelpers.showMessage(context, R.string.keyword_filter_voice_no_match)
            return
        }

        val heard = keywords.toMutableList()
        filterData.addKeyword(heard[0])
        showOverMenu(
            {
                showWords(requireNotNull(context).getString(R.string.keyword_filter_voice_title), heard, null)
            }
        )
    }

    companion object {
        private const val TAG = "KeywordFilterSettingsPresenter"

        // A grid feed (e.g. Subscriptions) gets more pages until it has this many videos. Rows (e.g. Home) come whole.
        private const val FEED_MIN_VIDEOS = 100
        private const val FEED_MAX_PAGES = 5
        private const val VOICE_MAX_RESULTS = 5

        // One at a time. The menu that started them might be gone when they finish.
        @SuppressLint("StaticFieldLeak") // made with the application context
        private var recognizer: SpeechRecognizer? = null
        private var feedAction: Job? = null

        /**
         * One keyword by its words. A list by its count: the ones that were there already hide the videos too.
         */
        private fun getHidingMessage(context: Context, keywords: List<String>): String = if (keywords.size == 1) {
            context.getString(R.string.keyword_filter_hiding, keywords[0])
        } else {
            context.resources.getQuantityString(R.plurals.keyword_filter_hiding_count, keywords.size, keywords.size)
        }

        private fun addFeedTitles(groups: List<MediaGroup?>?, feedTitles: FeedTitles) {
            if (groups == null) {
                return
            }

            for (group in groups) {
                if (group == null) {
                    continue
                }

                feedTitles.lastGroup = group
                feedTitles.pageGroups++

                val mediaItems = group.mediaItems ?: continue

                for (item in mediaItems) {
                    val title = item?.title
                    // Channel and playlist cards aren't filtered
                    if (item != null && item.videoId != null && title != null) {
                        feedTitles.titles.add(title)
                    }
                }
            }
        }

        private fun destroyRecognizer() {
            if (recognizer != null) {
                requireNotNull(recognizer).destroy()
                recognizer = null
            }
        }
    }
}
