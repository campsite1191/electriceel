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
import com.campsite1191.cove.manager.MotherActivity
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
import java.util.Collections
import java.util.LinkedHashSet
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
    private val mData: KeywordFilterData,
    private val mAppDialogPresenter: AppDialogPresenter,
    private val mKeywordWordsPresenter: KeywordWordsPresenter,
    // Lazy: Browse uses the video menu, which uses this presenter (see VideoMenuPresenter.appendHideKeywordsButton)
    private val mBrowsePresenter: Lazy<BrowsePresenter>,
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
        mAppDialogPresenter.context = context
        mAppDialogPresenter.showPanel(
            context!!.getString(R.string.keyword_filtering),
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
        options.add(createMenuItem(R.string.keyword_filter_keywords, Runnable { showKeywords() }))
        options.add(createMenuItem(R.string.keyword_filter_common, Runnable { showCommonKeywords() }))
        options.add(createMenuItem(R.string.keyword_filter_feed_words, Runnable { showFeeds() }))
        options.add(createMenuItem(R.string.keyword_filter_voice, Runnable { startVoiceInput() }))
        options.add(createMenuItem(R.string.keyword_filter_type, Runnable { showKeywordEditor() }))

        val title = context!!.getString(R.string.keyword_filtering)
        presenter.appendCheckedCategory(title, options)
    }

    /**
     * A checked word hides the videos with it in the title. It's checked already when it's a keyword.
     *
     * @param onFinish runs when the whole dialog closes
     */
    fun showWords(title: CharSequence, words: List<String>, onFinish: Runnable?) {
        // The caller's context localizes the dialog (see BasePresenter.context)
        mAppDialogPresenter.context = context

        val options = mutableListOf<OptionItem>()

        for (word in words) {
            options.add(
                UiOptionItem.from(
                    word,
                    { option ->
                        if (option.isSelected()) {
                            mData.addKeyword(word)
                        } else {
                            mData.removeKeyword(word)
                        }
                    },
                    mData.containsKeyword(word)
                )
            )
        }

        mAppDialogPresenter.appendCheckedCategory(title, options)
        mAppDialogPresenter.showDialog(title, onFinish)
    }

    /**
     * Over the Keyword filtering menu, so Back goes there. The menu opens again when the settings were closed (e.g. for the mic prompt).
     */
    private fun showOverMenu(showList: Runnable) {
        mAppDialogPresenter.context = context

        if (mAppDialogPresenter.isDialogShown()) {
            showList.run()
            return
        }

        // Before the menu is shown: a dialog that's still there shows it right away.
        // Posted: the menu is added to the stack first.
        mAppDialogPresenter.setOnStart(Runnable { Utils.post(showList) })
        show()
    }

    private fun createMenuItem(titleResId: Int, onSelect: Runnable): OptionItem {
        val item: OptionItem = UiOptionItem.from(context!!.getString(titleResId)) { onSelect.run() }
        item.setMenu(true)
        return item
    }

    /**
     * Unchecking removes a keyword. It stays in the list until the list is opened again, so it can be checked back.
     */
    private fun showKeywords() {
        if (mData.isEmpty) {
            MessageHelpers.showMessage(context, R.string.keyword_filter_no_keywords)
            return
        }

        showWords(context!!.getString(R.string.keyword_filter_keywords), mData.getKeywords(), null)
    }

    private fun showCommonKeywords() {
        showWords(context!!.getString(R.string.keyword_filter_common), KeywordFilter.COMMON_KEYWORDS.toList(), null)
    }

    /**
     * Over the settings, so they stay on the Keyword filtering menu. A keyword can be a few words, e.g. "funny cats", and a comma
     * starts another one: "funny cats, asmr" is two (see KeywordFilter.splitKeywords).
     */
    private fun showKeywordEditor() {
        // The dialog's own activity: the keyboard dialog opens behind the settings otherwise
        mAppDialogPresenter.context = context
        val context: Context = mAppDialogPresenter.context!!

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

            mData.addKeywords(keywords)
            MessageHelpers.showMessage(context, getHidingMessage(context, keywords))
            true
        }
    }

    private fun showFeeds() {
        val feeds: List<BrowseSection> = mBrowsePresenter.get().also { it.context = context }.getVideoSections()

        if (feeds.isEmpty()) {
            MessageHelpers.showMessage(context, R.string.keyword_filter_no_feeds)
            return
        }

        mAppDialogPresenter.context = context

        val options = mutableListOf<OptionItem>()

        for (feed in feeds) {
            val item: OptionItem = UiOptionItem.from(feed.getTitle()) { loadFeedWords(feed) }
            item.setMenu(true)
            options.add(item)
        }

        val title = context!!.getString(R.string.keyword_filter_feed_words)
        mAppDialogPresenter.appendCheckedCategory(title, options)
        mAppDialogPresenter.showDialog(title)
    }

    private fun loadFeedWords(feed: BrowseSection) {
        val content: Flow<List<MediaGroup>>? = mBrowsePresenter.get().also { it.context = context }.getSectionContentObserve(feed.id)

        if (content == null) {
            return
        }

        Coroutines.disposeActions(sFeedAction)
        MessageHelpers.showMessage(context, context!!.getString(R.string.keyword_filter_feed_loading, feed.getTitle()))
        loadFeedPage(feed, content, FeedTitles())
    }

    private fun loadFeedPage(feed: BrowseSection, page: Flow<List<MediaGroup>>, feedTitles: FeedTitles) {
        feedTitles.pages++
        feedTitles.pageGroups = 0

        // Rows come in parts
        sFeedAction = Coroutines.execute(
            page,
            { groups -> addFeedTitles(groups, feedTitles) },
            { error ->
                Log.e(TAG, String.format("Can't load the feed %s: %s", feed.getTitle(), error!!.message))

                if (feedTitles.titles.isEmpty()) {
                    MessageHelpers.showLongMessage(context, ErrorMessages.describe(error))
                } else {
                    showFeedWords(feed, feedTitles.titles)
                }
            },
            Runnable { onFeedPageLoaded(feed, feedTitles) }
        )
    }

    private fun onFeedPageLoaded(feed: BrowseSection, feedTitles: FeedTitles) {
        val grid: MediaGroup? = if (feedTitles.pageGroups == 1) feedTitles.lastGroup else null

        if (grid != null && grid.nextPageKey != null && feedTitles.titles.size < FEED_MIN_VIDEOS && feedTitles.pages < FEED_MAX_PAGES) {
            loadFeedPage(feed, getContentService().continueGroupObserve(grid).map { Collections.singletonList(it) }, feedTitles)
            return
        }

        showFeedWords(feed, feedTitles.titles)
    }

    private fun showFeedWords(feed: BrowseSection, titles: List<String>) {
        // Closed while loading
        if (!mAppDialogPresenter.also { it.context = context }.isDialogShown()) {
            return
        }

        val words: List<String> = KeywordFilter.getUniqueWords(titles)

        if (words.isEmpty()) {
            MessageHelpers.showMessage(context, context!!.getString(R.string.keyword_filter_feed_empty, feed.getTitle()))
            return
        }

        // The whole screen: a feed has too many words for the settings panel
        mKeywordWordsPresenter.also { it.context = context }.show(
            context!!.getString(R.string.keyword_filter_feed_words_title, feed.getTitle()), words,
            Runnable { showOverMenu(Runnable { showFeeds() }) } // Back to the feeds
        )
    }

    /**
     * The mic is asked for the first time. The settings close for the prompt and open again on the Keyword filtering menu.
     */
    private fun startVoiceInput() {
        val context = context!!

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            MessageHelpers.showLongMessage(context, R.string.keyword_filter_voice_unavailable)
            return
        }

        if (PermissionHelpers.hasMicPermissions(context)) {
            startListening()
            return
        }

        if (context !is MotherActivity) {
            return
        }

        val activity: MotherActivity = context

        // The prompt opens behind the settings otherwise
        mAppDialogPresenter.also { it.context = context }.closeDialog()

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
        val context = context!!

        destroyRecognizer()

        sRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        sRecognizer!!.setRecognitionListener(object : RecognitionListener {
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
        sRecognizer!!.startListening(intent)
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
        mData.addKeyword(heard[0])
        showOverMenu(Runnable {
            showWords(context!!.getString(R.string.keyword_filter_voice_title), heard, null)
        })
    }

    companion object {
        private const val TAG = "KeywordFilterSettingsPresenter"

        // A grid feed (e.g. Subscriptions) gets more pages until it has this many videos. Rows (e.g. Home) come whole.
        private const val FEED_MIN_VIDEOS = 100
        private const val FEED_MAX_PAGES = 5
        private const val VOICE_MAX_RESULTS = 5

        // One at a time. The menu that started them might be gone when they finish.
        @SuppressLint("StaticFieldLeak") // made with the application context
        private var sRecognizer: SpeechRecognizer? = null
        private var sFeedAction: Job? = null

        /**
         * One keyword by its words. A list by its count: the ones that were there already hide the videos too.
         */
        private fun getHidingMessage(context: Context, keywords: List<String>): String =
            if (keywords.size == 1) {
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
            if (sRecognizer != null) {
                sRecognizer!!.destroy()
                sRecognizer = null
            }
        }
    }
}
