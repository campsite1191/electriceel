package com.campsite1191.cove.presenter

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.SearchBar
import androidx.leanback.widget.SearchEditText
import androidx.leanback.widget.SearchOrbView
import androidx.leanback.widget.SpeechOrbView
import androidx.leanback.widget.SpeechRecognitionCallback
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.KeyHelpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.helpers.PermissionHelpers
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SearchData
import com.campsite1191.cove.smartyoutubetv2.common.utils.MicPermission
import com.campsite1191.cove.smartyoutubetv2.common.utils.TypingCorrection
import com.campsite1191.cove.BuildConfig
import com.campsite1191.cove.R
import com.campsite1191.cove.util.ViewUtil
import net.gotev.speech.GoogleVoiceTypingDisabledException
import net.gotev.speech.Speech
import net.gotev.speech.SpeechDelegate
import net.gotev.speech.SpeechRecognitionNotAvailable
import net.gotev.speech.SpeechUtil
import java.util.Locale

class ChannelHeaderPresenter : RowPresenter() {
    private var isKeyboardAutoShowEnabled = false
    private var isKeyboardFixEnabled = false
    private var badgeDrawable: Drawable? = null
    private var status = 0
    private var titleText: String? = null

    interface ChannelHeaderProvider {
        fun onSearchChange(newQuery: String?): Boolean
        fun onSearchSubmit(query: String?): Boolean
        fun onSearchSettingsClicked()
        fun getChannelTitle(): String?
    }

    open class ChannelHeaderCallback : Row(), ChannelHeaderProvider {
        override fun onSearchChange(newQuery: String?): Boolean {
            return false
        }

        override fun onSearchSubmit(query: String?): Boolean {
            return false
        }

        override fun onSearchSettingsClicked() {
        }

        override fun getChannelTitle(): String? {
            return null
        }
    }

    override fun createRowViewHolder(parent: ViewGroup): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val channelHeader = inflater.inflate(R.layout.channel_header, parent, false)
        init(channelHeader)

        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED)

        return ViewHolder(channelHeader)
    }

    private fun init(header: View) {
        val context = header.context
        val searchData = SearchData.instance(context)
        isKeyboardAutoShowEnabled = searchData.isKeyboardAutoShowEnabled
        isKeyboardFixEnabled = searchData.isKeyboardFixEnabled
        val searchBar = header.findViewById<SearchBar>(R.id.lb_search_bar)
        val searchOrbView = searchBar.findViewById<SearchOrbView>(R.id.lb_search_bar_search_orb)
        val speechOrbView = searchBar.findViewById<SpeechOrbView>(R.id.lb_search_bar_speech_orb)
        val searchTextEditor = searchBar.findViewById<SearchEditText>(R.id.lb_search_text_editor)
        val searchSettingsOrbView = searchBar.findViewById<SearchOrbView>(R.id.search_settings_orb)
        // Default recognizer. Used when there's no speech callbacks specified.
        searchBar.setSpeechRecognizer(SpeechRecognizer.createSpeechRecognizer(context))
        searchBar.setOnFocusChangeListener { _, _ ->
            Log.d(TAG, "search bar focused")
        }
        // Asked each time it's missing ("Ask every time" gives it for one visit), listening once it's given
        searchBar.setPermissionListener { MicPermission.run(context, searchBar::startRecognition) }
        searchTextEditor.setSelectAllOnFocus(true) // Select all on focus (easy clear previous search)
        searchTextEditor.setOnFocusChangeListener { v, focused ->
            Log.d(TAG, "on search field focused")

            if (isKeyboardAutoShowEnabled && focused) {
                Helpers.showKeyboardAlt(v.context, v)
            }
        }

        if (isKeyboardFixEnabled) {
            KeyHelpers.fixEnterKey(searchTextEditor)
        }

        // Search setting, as the search screen: no suggestions or corrections from the keyboard
        TypingCorrection.applySearchSetting(searchTextEditor)

        searchOrbView.setOnFocusChangeListener { v, focused ->
            if (focused) {
                Helpers.hideKeyboard(context, v)
            }
        }

        searchSettingsOrbView.setOnFocusChangeListener { v, focused ->
            if (focused) {
                Helpers.hideKeyboard(context, v)
            }
        }

        val previousListener = speechOrbView.onFocusChangeListener
        speechOrbView.setOnFocusChangeListener { v, focused ->
            if (!focused) {
                stopSpeechService(context)
            }

            // Fix: Enable edit field dynamic style: white/grey, listening/non listening
            previousListener?.onFocusChange(v, focused)
        }
    }

    override fun onBindRowViewHolder(vh: ViewHolder, item: Any?) {
        super.onBindRowViewHolder(vh, item)

        val provider = item as? ChannelHeaderProvider
        val searchBar = vh.view.findViewById<SearchBar>(R.id.lb_search_bar)
        val context = searchBar.context
        val searchOrbView = searchBar.findViewById<SearchOrbView>(R.id.lb_search_bar_search_orb)
        val speechOrbView = searchBar.findViewById<SpeechOrbView>(R.id.lb_search_bar_speech_orb)
        val searchTextEditor = searchBar.findViewById<SearchEditText>(R.id.lb_search_text_editor)
        val searchSettingsOrbView = searchBar.findViewById<SearchOrbView>(R.id.search_settings_orb)
        val channelName = provider?.getChannelTitle()
        searchBar.setTitle(channelName ?: context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.content_type_channel))
        when (SearchData.instance(context).speechRecognizerType) {
            SearchData.SPEECH_RECOGNIZER_SYSTEM -> {
                // NOP
            }
            SearchData.SPEECH_RECOGNIZER_INTENT -> {
                searchBar.setSpeechRecognizer(null)
                searchBar.setSpeechRecognitionCallback(RecognizerIntentCallback(context, provider, searchBar))
            }
            SearchData.SPEECH_RECOGNIZER_GOTEV -> {
                searchBar.setSpeechRecognizer(null)
                Speech.init(context)
                searchBar.setSpeechRecognitionCallback(GotevCallback(context, provider, searchBar, speechOrbView))
            }
        }
        searchBar.setSearchBarListener(object : SearchBar.SearchBarListener {
            override fun onSearchQueryChange(query: String?) {
                if (BuildConfig.DEBUG) Log.v(TAG, String.format("onSearchQueryChange %s %s", query, provider?.toString() ?: "(null)"))
                if (provider != null && query != null) {
                    retrieveResults(provider, query)
                }
            }

            override fun onSearchQuerySubmit(query: String?) {
                if (BuildConfig.DEBUG) Log.v(TAG, String.format("onSearchQuerySubmit %s", query))
                submitQuery(provider, query)
            }

            override fun onKeyboardDismiss(query: String?) {
                if (BuildConfig.DEBUG) Log.v(TAG, String.format("onKeyboardDismiss %s", query))
                // MOD: don't focus on results row after hiding keyboard
                //queryComplete();
            }
        })
        searchTextEditor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
                // NOP
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                // NOP
            }

            override fun afterTextChanged(s: Editable) {
                //Utils.enableScreensaver(getActivity(), true);
            }
        })
        searchOrbView.setOnOrbClickedListener { submitQuery(provider, searchTextEditor.text.toString()) }
        searchSettingsOrbView.setOnOrbClickedListener { provider?.onSearchSettingsClicked() }

        badgeDrawable?.let { setBadgeDrawable(searchBar, it) }
        titleText?.let { setTitle(searchBar, it) }
    }

    private inner class RecognizerIntentCallback(
        private val context: Context,
        private val provider: ChannelHeaderProvider?,
        private val searchBar: SearchBar
    ) : SpeechRecognitionCallback {
        override fun recognizeSpeech() {
            if (PermissionHelpers.hasMicPermissions(context)) {
                MessageHelpers.showMessage(context, com.campsite1191.cove.smartyoutubetv2.common.R.string.disable_mic_permission)
            }

            try {
                if (context is MotherActivity) {
                    context.addOnResult { requestCode, resultCode, data -> onActivityResult(requestCode, resultCode, data) }
                    context.startActivityForResult(getRecognizerIntent(searchBar), REQUEST_SPEECH)
                }
            } catch (e: ActivityNotFoundException) {
                Log.e(TAG, "Cannot find activity for speech recognizer", e)
            } catch (e: NullPointerException) {
                Log.e(TAG, "Speech recognizer can't obtain applicationInfo", e)
            }
        }

        private fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
            if (requestCode == REQUEST_SPEECH) {
                when (resultCode) {
                    Activity.RESULT_OK -> {
                        val result = getRecognizerResult(data)
                        if (result != null) {
                            submitQuery(provider, result)
                        }
                    }
                    Activity.RESULT_CANCELED -> Log.i(TAG, "Recognizer canceled")
                }
            }
        }
    }

    private inner class GotevCallback(
        private val context: Context,
        private val provider: ChannelHeaderProvider?,
        private val searchBar: SearchBar,
        private val speechOrbView: SpeechOrbView
    ) : SpeechRecognitionCallback {
        override fun recognizeSpeech() {
            if (!PermissionHelpers.hasMicPermissions(context)) {
                // Asked each time it's missing ("Ask every time" gives it for one visit), listening once it's given. The bar
                // counts as recognizing since this call: it starts over.
                MicPermission.run(context) {
                    searchBar.stopRecognition()
                    searchBar.startRecognition()
                }
                return
            }

            try {
                Speech.getInstance().startListening(object : SpeechDelegate {
                    override fun onStartOfSpeech() {
                        Log.i(TAG, "speech recognition is now active")
                        showListening(speechOrbView)
                    }

                    override fun onSpeechRmsChanged(value: Float) {
                        Log.d(TAG, "rms is now: $value")
                    }

                    override fun onSpeechPartialResults(results: List<String>) {
                        val str = StringBuilder()
                        for (res in results) {
                            str.append(res).append(" ")
                        }

                        val result = str.toString().trim()
                        Log.i(TAG, "partial result: $result")
                        applyExternalQuery(provider, searchBar, result, true)

                        showNotListening(speechOrbView)
                    }

                    override fun onSpeechResult(result: String) {
                        Log.i(TAG, "result: $result")
                        applyExternalQuery(provider, searchBar, result, true)

                        showNotListening(speechOrbView)
                    }
                })
            } catch (exc: SpeechRecognitionNotAvailable) {
                onSpeechUnavailable(exc)
            } catch (exc: GoogleVoiceTypingDisabledException) {
                onSpeechUnavailable(exc)
            }
        }

        private fun onSpeechUnavailable(exc: Exception) {
            Log.e(TAG, "Speech recognition is not available on this device!", exc)
            // You can prompt the user if he wants to install Google App to have
            // speech recognition, and then you can simply call:
            try {
                SpeechUtil.redirectUserToGoogleAppOnPlayStore(context)
            } catch (e: ActivityNotFoundException) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Returns an intent that can be used to request speech recognition.
     * Built from the base [RecognizerIntent.ACTION_RECOGNIZE_SPEECH] plus
     * extras:
     *
     *
     *  * [RecognizerIntent.EXTRA_LANGUAGE_MODEL] set to
     * [RecognizerIntent.LANGUAGE_MODEL_FREE_FORM]
     *  * [RecognizerIntent.EXTRA_PARTIAL_RESULTS] set to true
     *  * [RecognizerIntent.EXTRA_PROMPT] set to the search bar hint text
     *
     */
    private fun getRecognizerIntent(searchBar: SearchBar?): Intent {
        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        searchBar?.hint?.let { recognizerIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, it) }
        recognizerIntent.putExtra(EXTRA_LEANBACK_BADGE_PRESENT, badgeDrawable != null)
        return recognizerIntent
    }

    private fun getRecognizerResult(intent: Intent?): String? {
        val matches = intent?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        return if (matches != null && matches.size > 0) matches[0] else null
    }

    private fun submitQuery(provider: ChannelHeaderProvider?, query: String?) {
        if (query == null) {
            return
        }

        provider?.onSearchSubmit(query)
    }

    private fun retrieveResults(provider: ChannelHeaderProvider, searchQuery: String?) {
        if (BuildConfig.DEBUG) Log.v(TAG, "retrieveResults $searchQuery")
        if (provider.onSearchChange(searchQuery)) {
            status = status and QUERY_COMPLETE.inv()
        }
    }

    private fun stopSpeechService(context: Context) {
        // Note: Other services don't need to be stopped

        if (SearchData.instance(context).speechRecognizerType != SearchData.SPEECH_RECOGNIZER_GOTEV) {
            return
        }

        try {
            Speech.getInstance().stopListening()
        } catch (e: IllegalArgumentException) { // Speech service not registered/Android 4 (no such method)
            e.printStackTrace()
        } catch (e: NoSuchMethodError) {
            e.printStackTrace()
        }
    }

    private fun setTitle(searchBar: SearchBar?, title: String?) {
        titleText = title
        searchBar?.setTitle(title)
    }

    private fun setBadgeDrawable(searchBar: SearchBar?, drawable: Drawable?) {
        badgeDrawable = drawable
        searchBar?.badgeDrawable = drawable
    }

    private fun applyExternalQuery(provider: ChannelHeaderProvider?, searchBar: SearchBar?, query: String?, submit: Boolean) {
        if (query == null || searchBar == null) {
            return
        }
        searchBar.setSearchQuery(query)
        if (submit) {
            submitQuery(provider, query)
        }
    }

    private fun showListening(speechOrbView: SpeechOrbView?) {
        speechOrbView?.showListening()
    }

    private fun showNotListening(speechOrbView: SpeechOrbView?) {
        speechOrbView?.showNotListening()
    }

    private companion object {
        private val TAG = ChannelHeaderPresenter::class.java.simpleName
        private const val EXTRA_LEANBACK_BADGE_PRESENT = "LEANBACK_BADGE_PRESENT"
        private const val REQUEST_SPEECH = 0x00000010
        private const val RESULTS_CHANGED = 0x1
        private const val QUERY_COMPLETE = 0x2
    }
}
