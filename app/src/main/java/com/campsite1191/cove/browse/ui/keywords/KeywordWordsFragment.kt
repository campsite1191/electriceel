package com.campsite1191.cove.browse.ui.keywords

import android.content.Context
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import androidx.fragment.app.Fragment
import androidx.leanback.widget.HorizontalGridView
import androidx.leanback.widget.OnChildViewHolderSelectedListener
import androidx.leanback.widget.VerticalGridView
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.KeywordWordsPresenter
import com.campsite1191.cove.view.KeywordWordsView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The words on the whole screen: the letters are tabs above a grid of the words that start with the focused one.
 * The items look the same size in every state, only the colors change.
 */
@AndroidEntryPoint
class KeywordWordsFragment :
    Fragment(),
    KeywordWordsView {
    private companion object {
        private const val WORD_COLUMNS = 4

        /**
         * The color scheme sets the colors
         */
        private fun getThemeColor(context: Context, attr: Int, fallbackResId: Int): Int {
            val value = TypedValue()

            if (context.theme.resolveAttribute(attr, value, true) &&
                value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT
            ) {
                return value.data
            }

            return ContextCompat.getColor(context, fallbackResId)
        }
    }

    @Inject lateinit var mPresenter: KeywordWordsPresenter
    private var mTitleView: TextView? = null
    private var mDescriptionView: TextView? = null
    private var mLettersView: HorizontalGridView? = null
    private var mWordsView: VerticalGridView? = null
    private val mLetters = ArrayList<String>()
    private val mWordsByLetter = ArrayList<List<String>>()
    private val mLetterAdapter = LetterAdapter()
    private val mWordAdapter = WordAdapter()
    private var mCurrentLetter = 0
    private var mAccentColor = 0
    private var mFocusedBackgroundColor = 0
    private var mFocusedTextColor = 0
    private var mTextColor = 0
    private var mDimTextColor = 0
    private var mWordBackgroundColor = 0
    private var mCornerRadius = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mPresenter.view = this
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.keyword_words, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initColors(view.context)

        mTitleView = view.findViewById(R.id.keyword_words_title)
        mDescriptionView = view.findViewById(R.id.keyword_words_description)
        mLettersView = view.findViewById(R.id.keyword_words_letters)
        mWordsView = view.findViewById(R.id.keyword_words_grid)

        val lettersView = mLettersView!!
        lettersView.setHorizontalSpacing(resources.getDimensionPixelSize(R.dimen.keyword_letter_tab_spacing))
        lettersView.itemAnimator = null // the focused tab changes its colors in place
        lettersView.adapter = mLetterAdapter
        // The tabs switch on focus, so the words are there before moving down to them
        lettersView.setOnChildViewHolderSelectedListener(object : OnChildViewHolderSelectedListener() {
            override fun onChildViewHolderSelected(
                parent: RecyclerView,
                child: RecyclerView.ViewHolder?,
                position: Int,
                subposition: Int
            ) {
                selectLetter(position)
            }
        })

        val wordsView = mWordsView!!
        val wordSpacing = resources.getDimensionPixelSize(R.dimen.keyword_word_spacing)
        wordsView.setNumColumns(WORD_COLUMNS)
        wordsView.setColumnWidth(resources.getDimensionPixelSize(R.dimen.keyword_word_width))
        wordsView.setHorizontalSpacing(wordSpacing)
        wordsView.setVerticalSpacing(wordSpacing)
        wordsView.itemAnimator = null // a checked word changes its colors in place
        wordsView.adapter = mWordAdapter
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        mPresenter.onViewInitialized()
    }

    fun onFinish() {
        mPresenter.onFinish()
    }

    /**
     * Back from the words goes to the tabs, the grid remembers the current one
     *
     * @return the focus moved to the tabs
     */
    fun focusLetters(): Boolean {
        val wordsView = mWordsView
        if (wordsView == null || !wordsView.hasFocus()) {
            return false
        }

        return mLettersView!!.requestFocus()
    }

    override fun update(title: String, description: String, wordsByLetter: Map<String, List<String>>) {
        val titleView = mTitleView ?: return

        titleView.text = title
        mDescriptionView?.text = description

        mLetters.clear()
        mWordsByLetter.clear()

        for ((letter, words) in wordsByLetter) {
            mLetters.add(letter)
            mWordsByLetter.add(words)
        }

        mCurrentLetter = 0
        mLetterAdapter.notifyDataSetChanged()
        mWordAdapter.setWords(mWordsByLetter.firstOrNull() ?: emptyList())
        mLettersView?.setSelectedPosition(0)
        mLettersView?.requestFocus()
    }

    private fun selectLetter(position: Int) {
        if (position < 0 || position >= mWordsByLetter.size || position == mCurrentLetter) {
            return
        }

        val previous = mCurrentLetter
        mCurrentLetter = position

        updateLetter(previous)
        updateLetter(position)

        mWordAdapter.setWords(mWordsByLetter[position])
        mWordsView?.setSelectedPosition(0)
    }

    private fun updateLetter(position: Int) {
        val holder = mLettersView?.findViewHolderForAdapterPosition(position)

        if (holder is LetterViewHolder) {
            holder.updateState()
        }
    }

    private fun initColors(context: Context) {
        mAccentColor = getThemeColor(context, R.attr.brandAccentColor, R.color.fastlane_background)
        mFocusedBackgroundColor = getThemeColor(context, R.attr.cardSelectedBackground, R.color.card_selected_background_white)
        mFocusedTextColor = ContextCompat.getColor(context, R.color.card_selected_text_grey)
        mTextColor = ContextCompat.getColor(context, com.campsite1191.cove.R.color.white)
        mDimTextColor = ContextCompat.getColor(context, R.color.keyword_words_dim_text)
        mWordBackgroundColor = ContextCompat.getColor(context, R.color.keyword_word_background)
        mCornerRadius = context.resources.getDimension(R.dimen.keyword_tab_corner_radius)
    }

    private fun createBackground(): GradientDrawable {
        val background = GradientDrawable()
        background.cornerRadius = mCornerRadius
        return background
    }

    private inner class LetterViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val mLetterView: TextView = itemView.findViewById(R.id.keyword_letter)
        private val mUnderlineView: View = itemView.findViewById(R.id.keyword_letter_underline)
        private val mBackground: GradientDrawable = createBackground()

        init {
            mUnderlineView.setBackgroundColor(mAccentColor)
            itemView.background = mBackground
            itemView.setOnFocusChangeListener { _, _ -> updateState() }
        }

        fun bind(letter: String) {
            mLetterView.text = letter
            updateState()
        }

        fun updateState() {
            val isCurrent = adapterPosition == mCurrentLetter
            val isFocused = itemView.hasFocus()

            mBackground.setColor(if (isFocused) mFocusedBackgroundColor else 0)
            mLetterView.setTextColor(
                if (isFocused) {
                    mFocusedTextColor
                } else if (isCurrent) {
                    mTextColor
                } else {
                    mDimTextColor
                }
            )
            mUnderlineView.visibility = if (isCurrent) View.VISIBLE else View.INVISIBLE
        }
    }

    private inner class LetterAdapter : RecyclerView.Adapter<LetterViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LetterViewHolder = LetterViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.keyword_letter_tab, parent, false)
        )

        override fun onBindViewHolder(holder: LetterViewHolder, position: Int) {
            holder.bind(mLetters[position])
        }

        override fun getItemCount(): Int = mLetters.size
    }

    private inner class WordViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val mCheckView: ImageView = itemView.findViewById(R.id.keyword_word_check)
        private val mWordView: TextView = itemView.findViewById(R.id.keyword_word)
        private val mBackground: GradientDrawable = createBackground()
        private var mWord: String? = null

        init {
            itemView.background = mBackground
            itemView.setOnFocusChangeListener { _, _ -> updateState() }
            itemView.setOnClickListener {
                val word = mWord
                if (word != null) {
                    mPresenter.toggleKeyword(word)
                    updateState()
                }
            }
        }

        fun bind(word: String) {
            mWord = word
            mWordView.text = word
            updateState()
        }

        fun updateState() {
            val word = mWord
            val isChecked = word != null && mPresenter.isKeyword(word)
            val isFocused = itemView.hasFocus()
            val textColor = if (isFocused) mFocusedTextColor else mTextColor

            mBackground.setColor(
                if (isFocused) {
                    mFocusedBackgroundColor
                } else if (isChecked) {
                    mAccentColor
                } else {
                    mWordBackgroundColor
                }
            )
            mWordView.setTextColor(textColor)
            mCheckView.setColorFilter(textColor, PorterDuff.Mode.SRC_IN)
            mCheckView.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
        }
    }

    private inner class WordAdapter : RecyclerView.Adapter<WordViewHolder>() {
        private var mWords: List<String> = emptyList()

        fun setWords(words: List<String>) {
            mWords = words
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WordViewHolder = WordViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.keyword_word_item, parent, false)
        )

        override fun onBindViewHolder(holder: WordViewHolder, position: Int) {
            holder.bind(mWords[position])
        }

        override fun getItemCount(): Int = mWords.size
    }
}
