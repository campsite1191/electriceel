@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.modern.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.campsite1191.cove.R

@Composable
internal fun SearchHistoryDialog(
    query: String,
    onEdit: (String) -> Unit,
    onRemove: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var editing by remember(query) { mutableStateOf(false) }
    var confirmingClear by remember(query) { mutableStateOf(false) }
    var editedQuery by remember(query) { mutableStateOf(query) }
    val editRequester = remember { FocusRequester() }
    val actionRequester = remember { FocusRequester() }
    val cancelRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(editing, confirmingClear) {
        val requester = when {
            editing -> editRequester
            confirmingClear -> cancelRequester
            else -> actionRequester
        }
        var attempts = 0
        var focused = false
        while (attempts < 30 && !focused) {
            withFrameNanos { }
            focused = try {
                requester.requestFocus()
            } catch (e: IllegalStateException) {
                false
            }
            attempts++
        }
        if (editing && focused) {
            keyboard?.show()
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val dialogWidth = minOf(maxWidth * 0.84f, 560.dp)
            Surface(
                modifier = Modifier
                    .width(dialogWidth)
                    .heightIn(max = maxHeight * 0.9f),
                shape = MaterialTheme.shapes.extraLarge,
                color = colorScheme.surfaceContainerHigh.compositeOver(colorScheme.background),
                contentColor = colorScheme.onSurface,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        editing -> {
                            Text(
                                text = stringResource(R.string.edit_search),
                                style = MaterialTheme.typography.headlineSmallEmphasized
                            )
                            OutlinedTextField(
                                value = editedQuery,
                                onValueChange = { editedQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(editRequester),
                                label = { Text(stringResource(R.string.edit_search)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { onEdit(editedQuery) })
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HistoryDialogButton(
                                    text = stringResource(R.string.cancel_dialog),
                                    modifier = Modifier.weight(1f),
                                    onClick = onDismiss
                                )
                                HistoryDialogButton(
                                    text = stringResource(R.string.msg_done),
                                    modifier = Modifier.weight(1f),
                                    onClick = { onEdit(editedQuery) }
                                )
                            }
                        }

                        confirmingClear -> {
                            Text(
                                text = stringResource(R.string.clear_search_history),
                                style = MaterialTheme.typography.headlineSmallEmphasized
                            )
                            Text(
                                text = stringResource(R.string.search_clear_history_confirmation),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HistoryDialogButton(
                                    text = stringResource(R.string.cancel_dialog),
                                    requester = cancelRequester,
                                    modifier = Modifier.weight(1f),
                                    onClick = { confirmingClear = false }
                                )
                                HistoryDialogButton(
                                    text = stringResource(R.string.btn_confirm),
                                    destructive = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = onClear
                                )
                            }
                        }

                        else -> {
                            Text(
                                text = query,
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = colorScheme.onSurface
                            )
                            HistoryDialogButton(
                                text = stringResource(R.string.edit_search),
                                requester = actionRequester,
                                onClick = { editing = true }
                            )
                            HistoryDialogButton(
                                text = stringResource(R.string.remove_from_search_history),
                                onClick = onRemove
                            )
                            HistoryDialogButton(
                                text = stringResource(R.string.clear_search_history),
                                onClick = { confirmingClear = true }
                            )
                            HistoryDialogButton(
                                text = stringResource(R.string.cancel_dialog),
                                onClick = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDialogButton(
    text: String,
    onClick: () -> Unit,
    requester: FocusRequester? = null,
    destructive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var focused by remember { mutableStateOf(false) }
    val background by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseSurface
            destructive -> colorScheme.errorContainer
            else -> colorScheme.surfaceContainerHigh
        },
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "historyActionBackground"
    )
    val foreground by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseOnSurface
            destructive -> colorScheme.onErrorContainer
            else -> colorScheme.onSurface
        },
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "historyActionForeground"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        shape = MaterialTheme.shapes.extraLarge,
        color = background,
        contentColor = foreground,
        tonalElevation = if (destructive && !focused) 1.dp else 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = foreground
            )
        }
    }
}
