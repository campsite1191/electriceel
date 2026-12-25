package com.campsite1191.cove.browse.ui.keywords

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.KeywordWordsPresenter
import com.campsite1191.cove.ui.modern.compose.CoveTheme
import com.campsite1191.cove.ui.modern.compose.Palette
import com.campsite1191.cove.ui.modern.compose.rememberPalette
import com.campsite1191.cove.view.KeywordWordsView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The words on the whole screen: the letters are tabs above a grid of the words that start with the focused one.
 * The items look the same size in every state, only the colors change.
 */
@AndroidEntryPoint
class KeywordWordsFragment :
    Fragment(),
    KeywordWordsView {
    @JvmField @Inject var presenterValueBacking: KeywordWordsPresenter? = null
    private val presenterValue: KeywordWordsPresenter get() = requireNotNull(presenterValueBacking)
    private val mutableState = MutableStateFlow(KeywordWordsUiState())
    val state: StateFlow<KeywordWordsUiState> get() = mutableState.asStateFlow()
    private val controller = KeywordWordsController()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        presenterValue.view = this
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setContent {
            val uiState by state.collectAsState()

            CoveTheme {
                KeywordWordsScreen(
                    state = uiState,
                    controller = controller,
                    onLetterFocused = { index -> selectLetter(index) },
                    onWordClicked = { word -> toggleWord(word) }
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        presenterValue.onViewInitialized()
    }

    fun onFinish() {
        presenterValue.onFinish()
    }

    /**
     * Back from the words goes to the letters, the tabs remember the current one
     *
     * @return the focus moved to the letters
     */
    fun focusLetters(): Boolean = controller.focusLetters()

    override fun update(title: String, description: String, wordsByLetter: Map<String, List<String>>) {
        mutableState.update { it.update(title, description, wordsByLetter) { word -> presenterValue.isKeyword(word) } }
    }

    private fun selectLetter(index: Int) {
        mutableState.update { it.selectLetter(index) }
    }

    private fun toggleWord(word: String) {
        val isChecked = presenterValue.toggleKeyword(word)
        mutableState.update { it.setChecked(word, isChecked) }
    }
}

/**
 * The state of the keyword words screen: the words grouped by their letter, the letter shown and the words that hide their
 * videos.
 */
data class KeywordWordsUiState(
    val title: String = "",
    val description: String = "",
    val letters: List<String> = emptyList(),
    val wordsByLetter: List<List<String>> = emptyList(),
    val selectedLetter: Int = 0,
    val checkedWords: Set<String> = emptySet(),
    /** Bumped when the screen is filled again: the letters take the focus. */
    val focusGeneration: Long = 0
) {
    /** The words of the letter shown. */
    val words: List<String>
        get() = wordsByLetter.getOrElse(selectedLetter) { emptyList() }

    /**
     * @param isKeyword whether the word hides the videos whose title has it
     */
    fun update(
        title: String,
        description: String,
        wordsByLetter: Map<String, List<String>>,
        isKeyword: (String) -> Boolean
    ): KeywordWordsUiState {
        val entries = wordsByLetter.entries.toList()
        return copy(
            title = title,
            description = description,
            letters = entries.map { it.key },
            wordsByLetter = entries.map { it.value },
            selectedLetter = 0,
            checkedWords = entries.flatMap { it.value }.filter(isKeyword).toSet(),
            focusGeneration = focusGeneration + 1
        )
    }

    /**
     * A letter takes the focus: its words are shown. Out of range or the letter shown already: nothing changes.
     */
    fun selectLetter(index: Int): KeywordWordsUiState = if (index == selectedLetter || index !in wordsByLetter.indices) {
        this
    } else {
        copy(selectedLetter = index)
    }

    /**
     * The word was clicked: a checked word hides its videos.
     */
    fun setChecked(word: String, isChecked: Boolean): KeywordWordsUiState = copy(
        checkedWords = if (isChecked) checkedWords + word else checkedWords - word
    )
}

/**
 * Imperative hooks of the screen for the fragment that hosts it: back moves the focus from the words to the chosen letter.
 */
class KeywordWordsController {
    internal var selectedLetterRequester: FocusRequester? = null
    internal var wordsFocused = false

    /**
     * @return the focus moved to the chosen letter
     */
    fun focusLetters(): Boolean {
        if (!wordsFocused) {
            return false
        }

        val requester = selectedLetterRequester ?: return false

        return try {
            requester.requestFocus()
            true
        } catch (e: IllegalStateException) {
            // Not attached
            false
        }
    }
}

/**
 * The keyword words screen: the letters as tabs, the words of the chosen letter as a grid of four columns.
 */
@Composable
internal fun KeywordWordsScreen(
    state: KeywordWordsUiState,
    controller: KeywordWordsController,
    onLetterFocused: (Int) -> Unit,
    onWordClicked: (String) -> Unit
) {
    val palette = rememberPalette()
    val lettersState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val firstLetterRequester = remember { FocusRequester() }
    val firstWordRequester = remember { FocusRequester() }

    LaunchedEffect(state.focusGeneration) {
        if (state.letters.isEmpty()) {
            return@LaunchedEffect
        }

        lettersState.scrollToItem(0)
        // The screen may not be laid out yet: try the next frames
        repeat(FOCUS_ATTEMPTS) {
            try {
                firstLetterRequester.requestFocus()
                return@LaunchedEffect
            } catch (e: IllegalStateException) {
                withFrameNanos { }
            }
        }
    }

    LaunchedEffect(state.selectedLetter, state.focusGeneration) {
        if (state.words.isNotEmpty()) {
            gridState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = dimensionResource(R.dimen.keyword_words_padding_horizontal))
            .padding(top = dimensionResource(R.dimen.keyword_words_padding_vertical))
    ) {
        Text(
            text = state.title,
            style = MaterialTheme.typography.headlineSmall,
            color = palette.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = state.description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = DESCRIPTION_TOP)
        )
        LazyRow(
            state = lettersState,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.keyword_letter_tab_spacing)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = dimensionResource(R.dimen.keyword_words_section_spacing))
                .height(dimensionResource(R.dimen.keyword_letter_tab_height))
        ) {
            itemsIndexed(state.letters) { index, letter ->
                val requester = remember(index) {
                    if (index == 0) firstLetterRequester else FocusRequester()
                }
                val isCurrent = index == state.selectedLetter

                DisposableEffect(requester, isCurrent) {
                    if (isCurrent) {
                        controller.selectedLetterRequester = requester
                    }
                    onDispose {
                        if (isCurrent && controller.selectedLetterRequester === requester) {
                            controller.selectedLetterRequester = null
                        }
                    }
                }

                LetterTab(
                    letter = letter,
                    isCurrent = isCurrent,
                    palette = palette,
                    focusRequester = requester,
                    downRequester = if (state.words.isNotEmpty()) firstWordRequester else null,
                    onFocused = { onLetterFocused(index) }
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.FixedSize(dimensionResource(R.dimen.keyword_word_width)),
            state = gridState,
            contentPadding = PaddingValues(bottom = dimensionResource(R.dimen.keyword_words_padding_vertical)),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.keyword_word_spacing)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.keyword_word_spacing)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = dimensionResource(R.dimen.keyword_words_section_spacing))
                .onFocusChanged { controller.wordsFocused = it.hasFocus }
        ) {
            gridItemsIndexed(state.words) { index, word ->
                WordTile(
                    word = word,
                    isChecked = word in state.checkedWords,
                    palette = palette,
                    focusRequester = if (index == 0) firstWordRequester else null,
                    onClick = { onWordClicked(word) }
                )
            }
        }
    }
}

/**
 * One letter of the tabs: the focused tab takes the focused pill, the letter shown is underlined with the accent.
 */
@Composable
private fun LetterTab(
    letter: String,
    isCurrent: Boolean,
    palette: Palette,
    focusRequester: FocusRequester,
    downRequester: FocusRequester?,
    onFocused: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .width(dimensionResource(R.dimen.keyword_letter_tab_width))
            .height(dimensionResource(R.dimen.keyword_letter_tab_height))
            .focusRequester(focusRequester)
            .then(if (downRequester != null) Modifier.focusProperties { down = downRequester } else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) {
                    onFocused()
                }
            }
            .focusable()
            .clip(RoundedCornerShape(dimensionResource(R.dimen.keyword_tab_corner_radius)))
            .background(if (focused) palette.focusedPill else Color.Transparent)
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleLarge,
            color = if (focused) {
                palette.onFocusedPill
            } else if (isCurrent) {
                palette.primary
            } else {
                palette.inactive
            },
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = dimensionResource(R.dimen.keyword_letter_underline_margin))
                .fillMaxWidth()
                .height(dimensionResource(R.dimen.keyword_letter_underline_height))
                .background(if (isCurrent) palette.accent else Color.Transparent)
        )
    }
}

/**
 * One word of the grid: checked, it takes the accent and shows its check; focused, the focused pill.
 */
@Composable
private fun WordTile(
    word: String,
    isChecked: Boolean,
    palette: Palette,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val contentColor = when {
        focused -> palette.onFocusedPill
        isChecked -> palette.onAccent
        else -> palette.primary
    }
    val background = when {
        focused -> palette.focusedPill
        isChecked -> palette.accent
        else -> palette.surface10
    }

    Row(
        modifier = Modifier
            .width(dimensionResource(R.dimen.keyword_word_width))
            .height(dimensionResource(R.dimen.keyword_word_height))
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(dimensionResource(R.dimen.keyword_tab_corner_radius)))
            .background(background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = dimensionResource(R.dimen.keyword_word_padding_horizontal)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.keyword_word_check),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier
                .size(dimensionResource(R.dimen.keyword_word_check_size))
                .alpha(if (isChecked) 1f else 0f)
        )
        Text(
            text = word,
            style = MaterialTheme.typography.titleLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = dimensionResource(R.dimen.keyword_word_check_margin))
        )
    }
}

private const val FOCUS_ATTEMPTS = 15

/** Between the description and the title. */
private val DESCRIPTION_TOP = 4.dp
