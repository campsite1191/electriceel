@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.di.SearchDataEntryPoint
import com.campsite1191.cove.ui.components.CovePillButton
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.helpers.MessageHelpers

/**
 * Material 3 Expressive Compose dialog backing [SimpleEditDialog].
 */
internal object ComposeEditDialog {

    fun show(
        context: Context,
        dialogTitle: String,
        dialogHint: String?,
        defaultValue: String?,
        onChange: SimpleEditDialog.OnChange,
        onDismiss: Runnable?,
        inputType: Int,
        characters: String?,
        isEmptyAllowed: Boolean,
        isSearch: Boolean,
        pasteLineSeparator: String
    ) {
        val dialog = ComponentDialog(context, R.style.CoveEditDialog)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
            attributes = attributes.apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = context.resources.getDimensionPixelSize(R.dimen.edit_dialog_top)
            }
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        }

        if (onDismiss != null) {
            dialog.setOnDismissListener { onDismiss.run() }
        }

        val autoCorrect = if (isSearch) {
            !SearchDataEntryPoint.from(context).isTypingCorrectionDisabled
        } else {
            (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0 &&
                (inputType and InputType.TYPE_TEXT_VARIATION_PASSWORD) == 0
        }

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CoveTheme {
                    EditDialogContent(
                        title = dialogTitle,
                        hint = dialogHint ?: dialogTitle,
                        defaultValue = defaultValue.orEmpty(),
                        inputType = inputType,
                        characters = characters,
                        isEmptyAllowed = isEmptyAllowed,
                        autoCorrect = autoCorrect,
                        onPaste = { current ->
                            val clipboard = ContextCompat.getSystemService(context, ClipboardManager::class.java)
                            val clip: ClipData? = clipboard?.primaryClip
                            val raw = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context) else null
                            val pasted = SimpleEditDialog.toOneLine(raw, pasteLineSeparator).let { s ->
                                if (characters != null) s.filter { it in characters } else s
                            }
                            if (pasted.isEmpty()) {
                                MessageHelpers.showMessage(context, R.string.clipboard_empty)
                                null
                            } else {
                                val start = minOf(current.selection.start, current.selection.end).coerceIn(0, current.text.length)
                                val end = maxOf(current.selection.start, current.selection.end).coerceIn(0, current.text.length)
                                val nextText = current.text.substring(0, start) + pasted + current.text.substring(end)
                                TextFieldValue(nextText, TextRange(start + pasted.length))
                            }
                        },
                        onCancel = { dialog.dismiss() },
                        onSubmit = { value ->
                            if (onChange.onChange(value)) {
                                dialog.dismiss()
                            }
                        }
                    )
                }
            }
        }
        dialog.setContentView(composeView)

        try {
            dialog.show()
        } catch (e: RuntimeException) {
            e.printStackTrace()
            MessageHelpers.showMessage(context, e.message)
        }
    }
}

@Composable
private fun EditDialogContent(
    title: String,
    hint: String,
    defaultValue: String,
    inputType: Int,
    characters: String?,
    isEmptyAllowed: Boolean,
    autoCorrect: Boolean,
    onPaste: (TextFieldValue) -> TextFieldValue?,
    onCancel: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val fieldRequester = remember { FocusRequester() }
    var fieldValue by remember {
        mutableStateOf(TextFieldValue(defaultValue, TextRange(defaultValue.length)))
    }
    var emptyError by remember { mutableStateOf(false) }

    val isPassword = (inputType and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_PASSWORD
    val isNumber = (inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER
    val isUri = (inputType and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_URI
    val isCapSentences = (inputType and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) != 0

    val submitAction = {
        val text = fieldValue.text
        if (text.isEmpty() && !isEmptyAllowed) {
            emptyError = true
        } else {
            emptyError = false
            onSubmit(text)
        }
    }

    LaunchedEffect(Unit) {
        runCatching { fieldRequester.requestFocus() }
    }

    Surface(
        modifier = Modifier.width(480.dp),
        shape = RoundedCornerShape(28.dp),
        color = colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = colorScheme.onSurface
            )

            OutlinedTextField(
                value = fieldValue,
                onValueChange = { next ->
                    val filtered = if (characters != null) {
                        val f = next.text.filter { it in characters }
                        if (f == next.text) next else next.copy(text = f, selection = TextRange(f.length))
                    } else {
                        next
                    }
                    fieldValue = filtered
                    if (filtered.text.isNotEmpty()) emptyError = false
                },
                singleLine = true,
                isError = emptyError,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colorScheme.inverseSurface,
                    unfocusedBorderColor = colorScheme.outlineVariant,
                    focusedContainerColor = colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = colorScheme.surfaceContainerLow
                ),
                placeholder = {
                    Text(
                        text = if (emptyError) stringResource(R.string.enter_value) else hint,
                        color = if (emptyError) colorScheme.error else colorScheme.onSurfaceVariant
                    )
                },
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    capitalization = if (isCapSentences) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                    autoCorrectEnabled = autoCorrect,
                    keyboardType = when {
                        isPassword -> KeyboardType.Password
                        isNumber -> KeyboardType.Number
                        isUri -> KeyboardType.Uri
                        else -> KeyboardType.Text
                    },
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitAction() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter -> {
                                    submitAction()
                                    true
                                }
                                Key.DirectionDown -> {
                                    focusManager.moveFocus(FocusDirection.Down)
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CovePillButton(
                    onClick = { onPaste(fieldValue)?.let { fieldValue = it } },
                    containerColor = colorScheme.surfaceContainerHighest,
                    contentColor = colorScheme.onSurface
                ) {
                    Text(stringResource(android.R.string.paste))
                }
                CovePillButton(
                    onClick = onCancel,
                    containerColor = colorScheme.surfaceContainerHighest,
                    contentColor = colorScheme.onSurface
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                CovePillButton(
                    onClick = submitAction,
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        }
    }
}
