package com.campsite1191.cove.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.ui.components.CoveIcons
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.sentenceCase
import com.campsite1191.cove.ui.dialogs.DialogPageRequest
import com.campsite1191.cove.ui.navigation.DestinationHandle
import com.campsite1191.cove.view.SettingsCardsView

/** Imperative back hook for the settings destination. */
class SettingsHandle internal constructor(
    private val back: () -> Boolean,
    private val save: (Int) -> Unit
) : DestinationHandle {
    override fun onBackPressed(): Boolean = back()
    fun onViewSaved(selectedPosition: Int) = save(selectedPosition)
}

private class SettingsDestinationState : SettingsCardsView {
    var title by mutableStateOf("")
    var cardsTitle by mutableStateOf<String?>(null)
    var items by mutableStateOf<List<SettingsItem>>(emptyList())
    var focusIndex by mutableIntStateOf(0)
    var finishAction: (() -> Unit)? = null

    override val selectedPosition: Int
        get() = focusIndex

    override fun update(title: String, cardsTitle: String, items: List<SettingsItem>, selectedPosition: Int) {
        this.cardsTitle = cardsTitle
        this.title = if (pathTitle.isNotEmpty()) pathTitle else title
        this.items = items
        focusIndex = selectedPosition.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    }

    /** The route path, if any: shown as the title when there is one. */
    var pathTitle: String = ""

    override fun finish() {
        finishAction?.invoke()
    }
}

@Composable
fun SettingsDestination(
    path: String?,
    onFinish: () -> Unit,
    onHandleAvailable: (SettingsHandle?) -> Unit = {}
) {
    val context = LocalContext.current
    val presenter = remember { SettingsCardsEntryPoint.from(context) }
    val dialogPresenter = remember { AppDialogEntryPoint.from(context) }
    val state = remember {
        SettingsDestinationState().apply {
            pathTitle = path?.split(" - ")?.joinToString(" - ") { it.sentenceCase() ?: it } ?: ""
        }
    }
    state.finishAction = onFinish

    DisposableEffect(presenter, state) {
        presenter.view = state
        presenter.onViewInitialized()
        onDispose {
            if (!presenter.isReplacedView(state)) {
                presenter.onViewSaved(state.selectedPosition)
                presenter.onViewDestroyed()
            }
        }
    }

    val handle = remember(state) {
        SettingsHandle(
            back = { presenter.goBack() },
            save = { presenter.onViewSaved(it) }
        )
    }
    DisposableEffect(handle) {
        onHandleAvailable(handle)
        onDispose { onHandleAvailable(null) }
    }

    CoveTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(start = 48.dp, top = 36.dp, end = 48.dp)
        ) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                val focusRequesters = remember(state.items.size) { List(state.items.size) { FocusRequester() } }
                LaunchedEffect(state.items, state.focusIndex) {
                    focusRequesters.getOrNull(state.focusIndex)?.let {
                        try { it.requestFocus() } catch (_: IllegalStateException) {}
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                ) {
                    itemsIndexed(state.items) { index, item ->
                        val focused = state.items.getOrNull(state.focusIndex) === item
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .focusRequester(focusRequesters[index])
                                .onFocusChanged { if (it.isFocused) state.focusIndex = index }
                                .background(
                                    color = if (focused) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { openItem(context, presenter, dialogPresenter, state, item) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val icon = CoveIcons.forSettings(item.imageResId).let { if (it == 0) item.imageResId else it }
                            if (icon > 0) {
                                Icon(
                                    painter = painterResource(icon),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = if (icon > 0) 12.dp else 0.dp)
                            )
                        }
                    }
                }
                val focusedItem = state.items.getOrNull(state.focusIndex)
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (focusedItem != null) {
                        val icon = CoveIcons.forSettings(focusedItem.imageResId).let { if (it == 0) focusedItem.imageResId else it }
                        if (icon > 0) {
                            Icon(
                                painter = painterResource(icon),
                                contentDescription = null,
                                modifier = Modifier.size(72.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = focusedItem.title.sentenceCase() ?: focusedItem.title,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.padding(top = 16.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val description = focusedItem.description
                        if (!description.isNullOrEmpty()) {
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openItem(
    context: android.content.Context,
    presenter: SettingsCardsPresenter,
    dialogPresenter: com.campsite1191.cove.presenter.AppDialogPresenter,
    state: SettingsDestinationState,
    item: SettingsItem
) {
    val onClick = item.onClick
    val path = presenter.getPath(item.title)
    dialogPresenter.context = context
    dialogPresenter.titlePrefix = state.cardsTitle
    dialogPresenter.titlePath = path
    dialogPresenter.enableNestedTitles(true)
    dialogPresenter.updateRebuild(if (item.isRebuildable) onClick else null)
    try {
        DialogPageRequest.requestPage(path)
        onClick.run()
    } finally {
        dialogPresenter.titlePrefix = null
        dialogPresenter.titlePath = null
        dialogPresenter.enableNestedTitles(false)
        dialogPresenter.updateRebuild(null)
    }
}
