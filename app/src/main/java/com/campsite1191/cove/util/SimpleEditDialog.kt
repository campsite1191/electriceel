package com.campsite1191.cove.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import android.content.res.ColorStateList
import androidx.appcompat.app.AlertDialog
import com.campsite1191.cove.R
import com.campsite1191.cove.util.helpers.KeyHelpers
import com.campsite1191.cove.util.helpers.MessageHelpers

class SimpleEditDialog private constructor() {
    fun interface OnChange {
        fun onChange(newValue: String): Boolean
    }

    /**
     * The look of the dialogs shown without one: set by the app at start, which owns its UI.
     */
    fun interface LookProvider {
        fun create(context: Context): DialogLook
    }

    companion object {
        /**
         * No microphone key on the keyboard: "nm" for the AOSP keyboards, the other for Gboard (Android TV's included)
         */
        private const val NO_MICROPHONE = "nm,com.google.android.inputmethod.latin.noMicrophoneKey"

        /**
         * What an IPv4 address is typed with, on the number pad
         */
        @VisibleForTesting
        const val IPV4_CHARACTERS = "0123456789."

        @VisibleForTesting
        val IPV4_INPUT_TYPE: Int = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL

        /**
         * What the lines of a pasted text are joined with: the fields are single-line
         */
        @VisibleForTesting
        const val LINE_SEPARATOR = " "

        /**
         * As [LINE_SEPARATOR], in a list's field: each line stays an item of the list
         */
        @VisibleForTesting
        const val LIST_LINE_SEPARATOR = ", "

        var lookProvider: LookProvider? = null

        fun show(context: Context?, dialogTitle: String, defaultValue: String?, onChange: OnChange) {
            show(context, dialogTitle, dialogTitle, defaultValue, onChange, null)
        }

        fun show(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange) {
            show(context, dialogTitle, dialogHint, defaultValue, onChange, null)
        }

        fun show(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange, onDismiss: Runnable?) {
            show(context, dialogTitle, dialogHint, defaultValue, onChange, onDismiss, InputType.TYPE_NULL)
        }

        fun showPassword(context: Context?, dialogTitle: String, defaultValue: String?, onChange: OnChange) {
            showPassword(context, dialogTitle, defaultValue, onChange, null)
        }

        fun showPassword(context: Context?, dialogTitle: String, defaultValue: String?, onChange: OnChange, onDismiss: Runnable?) {
            show(context, dialogTitle, dialogTitle, defaultValue, onChange, onDismiss, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        }

        /**
         * A text that may be left empty, e.g. a login's name: an empty field is a value too ("").
         */
        fun showOptional(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange) {
            show(context, dialogTitle, dialogHint, defaultValue, onChange, null, InputType.TYPE_NULL, null, null, true, false, null, LINE_SEPARATOR)
        }

        /**
         * As [showPassword], but it may be left empty: an empty field is a value too, e.g. a proxy with no password.
         */
        fun showPasswordOptional(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange) {
            show(
                context, dialogTitle, dialogHint, defaultValue, onChange, null,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, null, null, true, false, null, LINE_SEPARATOR
            )
        }

        /**
         * A search, e.g. inside a channel: the keyboard's corrections as the search setting has them (off by default)
         */
        fun showSearch(context: Context?, dialogTitle: String, defaultValue: String?, onChange: OnChange) {
            showSearch(context, dialogTitle, defaultValue, onChange, false)
        }

        /**
         * @param isEmptyAllowed an empty field is a value too (e.g. a filter cleared), given to onChange as ""
         */
        fun showSearch(context: Context?, dialogTitle: String, defaultValue: String?, onChange: OnChange, isEmptyAllowed: Boolean) {
            show(
                context, dialogTitle, dialogTitle, defaultValue, onChange, null, InputType.TYPE_NULL, null, null, isEmptyAllowed, true, null,
                LINE_SEPARATOR
            )
        }

        /**
         * A list, e.g. of keywords, its items split by a comma: a pasted text keeps its lines as items
         */
        fun showList(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange) {
            show(
                context, dialogTitle, dialogHint, defaultValue, onChange, null, InputType.TYPE_NULL, null, null, false, false, null,
                LIST_LINE_SEPARATOR
            )
        }

        /**
         * A name, e.g. of a subscription group: the keyboard starts with a capital letter
         */
        fun showName(context: Context?, dialogTitle: String, defaultValue: String?, onChange: OnChange) {
            show(context, dialogTitle, dialogTitle, defaultValue, onChange, null, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        }

        /**
         * An address, e.g. of a server: no autocorrection, no suggestions, no capital letter, no voice input. The layout's type
         * (textUri|textPersonName) adds up to a postal address, which keyboards autocorrect.
         */
        fun showUrl(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange) {
            showUrl(context, dialogTitle, dialogHint, defaultValue, onChange, null, false)
        }

        /**
         * As [showUrl], in the look of the screen it's shown on (e.g. the custom theme
         * editor's), not the skin's
         */
        fun showUrl(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange, look: DialogLook?) {
            show(
                context, dialogTitle, dialogHint, defaultValue, onChange, null,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, null, NO_MICROPHONE,
                false, false, look, LINE_SEPARATOR
            )
        }

        /**
         * @param onDismiss once it's closed: by OK, Cancel or Back. Null for nothing.
         * @param isEmptyAllowed an empty field is a value too (e.g. an optional server cleared), given to onChange as ""
         */
        fun showUrl(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange, onDismiss: Runnable?, isEmptyAllowed: Boolean) {
            show(
                context, dialogTitle, dialogHint, defaultValue, onChange, onDismiss,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, null, NO_MICROPHONE,
                isEmptyAllowed, false, null, LINE_SEPARATOR
            )
        }

        /**
         * An IPv4 address, e.g. of a DNS server: the keyboard's number pad, with its dot, instead of the letters. Digits and dots only,
         * any number of dots: the number pad's own filter takes one dot, or the locale's decimal separator in its place (a comma in
         * German).
         *
         * @param onDismiss once it's closed: by OK, Cancel or Back. Null for nothing.
         * @param isEmptyAllowed an empty field is a value too (e.g. an optional server cleared), given to onChange as ""
         */
        fun showIpv4Address(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange, onDismiss: Runnable?, isEmptyAllowed: Boolean) {
            show(
                context, dialogTitle, dialogHint, defaultValue, onChange, onDismiss,
                IPV4_INPUT_TYPE, IPV4_CHARACTERS, NO_MICROPHONE, isEmptyAllowed, false, null, LINE_SEPARATOR
            )
        }

        private fun show(context: Context?, dialogTitle: String, dialogHint: String?, defaultValue: String?, onChange: OnChange, onDismiss: Runnable?, inputType: Int) {
            show(context, dialogTitle, dialogHint, defaultValue, onChange, onDismiss, inputType, null, null, false, false, null, LINE_SEPARATOR)
        }

        /**
         * @param inputType the InputType.TYPE_* of the field, or [InputType.TYPE_NULL] for the one of the layout
         * @param characters the only ones the field takes, typed or pasted, null for any. The keyboard is still the inputType's.
         * @param privateImeOptions for the keyboard (see EditorInfo.privateImeOptions), null for none
         * @param isSearch the search setting turns the keyboard's corrections off (see [TypingCorrection])
         * @param look of the screen it's shown on, null for the app's default look (see lookProvider)
         * @param pasteLineSeparator what the lines of a pasted text are joined with
         */
        private fun show(
            context: Context?,
            dialogTitle: String,
            dialogHint: String?,
            defaultValue: String?,
            onChange: OnChange,
            onDismiss: Runnable?,
            inputType: Int,
            characters: String?,
            privateImeOptions: String?,
            isEmptyAllowed: Boolean,
            isSearch: Boolean,
            look: DialogLook?,
            pasteLineSeparator: String
        ) {
            val dialogLook = look ?: context?.let { lookProvider?.create(it) }
            val dialogContext = requireNotNull(context)
            val builder = AlertDialog.Builder(dialogContext, dialogLook?.theme ?: com.campsite1191.cove.R.style.AppDialog)
            val padding = (10 * dialogContext.resources.displayMetrics.scaledDensity).toInt()
            val editField = EditText(dialogContext).apply {
                id = R.id.simple_edit_value
                setHint(R.string.simple_edit_value_hint)
                setImeOptions(EditorInfo.IME_ACTION_DONE)
                setTextColor(ContextCompat.getColor(dialogContext, R.color.dialog_text_color))
                setHintTextColor(ContextCompat.getColor(dialogContext, R.color.white_20))
                backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(dialogContext, R.color.dialog_text_color))
            }
            val contentView: View = LinearLayout(dialogContext).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(padding, padding, padding, padding)
                addView(editField, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            }

            if (characters != null) {
                setCharacters(editField, characters, inputType)
            } else if (inputType != InputType.TYPE_NULL) {
                editField.setInputType(inputType)
            } else {
                editField.setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_VARIATION_PERSON_NAME)
            }

            if (isSearch) {
                TypingCorrection.applySearchSetting(editField)
            }

            if (privateImeOptions != null) {
                editField.setPrivateImeOptions(privateImeOptions)
            }

            KeyHelpers.fixShowKeyboard(editField)

            editField.setText(defaultValue)
            editField.setHint(dialogHint)
            editField.setNextFocusDownId(android.R.id.button1) // OK button

            if (defaultValue != null) { // move cursor to the end
                editField.setSelection(defaultValue.length)
            }

            // keep empty, will override below.
            // https://stackoverflow.com/a/15619098/5379584
            val configDialog = builder
                .setTitle(dialogTitle)
                .setView(contentView)
                .setPositiveButton(android.R.string.ok) { _, _ -> }
                .setNegativeButton(android.R.string.cancel) { _, _ -> }
                // The remote has no way to paste into the field
                .setNeutralButton(android.R.string.paste) { _, _ -> }
                .create()

            if (onDismiss != null) {
                configDialog.setOnDismissListener { onDismiss.run() }
            }

            // Enter presses OK, whether the keyboard sends an action or the Enter key itself (e.g. a hardware keyboard)
            editField.setOnEditorActionListener { _, actionId, event ->
                val isEnterKey = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER

                if (actionId != EditorInfo.IME_ACTION_DONE && actionId != EditorInfo.IME_ACTION_NEXT && !isEnterKey) {
                    return@setOnEditorActionListener false
                }

                // Once per press: the key comes down and up, and a keyboard might send the action and the key both
                if ((event == null || event.action == KeyEvent.ACTION_DOWN) && configDialog.isShowing) {
                    configDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }

                true
            }

            try {
                configDialog.show()
            } catch (e: RuntimeException) {
                // BadTokenException: Unable to add window -- token null is not for an application
                // RuntimeException: InputChannel is not initialized
                e.printStackTrace()
                MessageHelpers.showMessage(context, e.message)
                return
            }

            configDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newValue = editField.text.toString()

                if (newValue.isEmpty() && !isEmptyAllowed) {
                    // Empty fields not allowed
                    editField.setHint(R.string.enter_value)
                    return@setOnClickListener
                }

                val dismiss = onChange.onChange(newValue)

                if (dismiss) {
                    configDialog.dismiss()
                }
            }

            configDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener { configDialog.dismiss() }

            // Stays open: the pasted text can be checked before OK
            configDialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { paste(context, editField, pasteLineSeparator) }

            if (dialogLook != null) {
                dialogLook.apply(configDialog, contentView as ViewGroup)
            }

            // editField.setNextFocusDownId(configDialog.getButton(AlertDialog.BUTTON_POSITIVE).getId()); // OK button
        }

        /**
         * The field takes these characters only, typed or pasted, and the keyboard is the inputType's: the listener's own type would be
         * set otherwise. The text the field opens with isn't filtered: a value saved before shows as it is.
         */
        @VisibleForTesting
        fun setCharacters(editField: EditText, characters: String, inputType: Int) {
            editField.setKeyListener(DigitsKeyListener.getInstance(characters))
            editField.setRawInputType(inputType)
        }

        /**
         * Puts the clipboard's text in place of the selection, or at the cursor
         */
        private fun paste(context: Context?, editField: EditText, lineSeparator: String) {
            val clipboard = context?.let { ContextCompat.getSystemService(it, ClipboardManager::class.java) }
            val clip: ClipData? = clipboard?.primaryClip
            val text: CharSequence? = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context) else null
            val pasted = toOneLine(text, lineSeparator)

            if (pasted.isEmpty()) {
                MessageHelpers.showMessage(context, R.string.clipboard_empty)
                return
            }

            val editable: Editable = editField.text
            // -1 when the field never had the cursor
            val start = Math.max(0, Math.min(editField.selectionStart, editField.selectionEnd))
            val end = Math.max(0, Math.max(editField.selectionStart, editField.selectionEnd))

            editable.replace(start, end, pasted)
            editField.setSelection(start + pasted.length)
            editField.requestFocus()
        }

        /**
         * One line, as the fields are: the lines are joined with the separator, and the blank ones and the spaces around them left out
         *
         * @return empty for null
         */
        @VisibleForTesting
        fun toOneLine(text: CharSequence?, lineSeparator: String): String = if (text != null) text.toString().trim().replace("\\s*[\\r\\n]+\\s*".toRegex(), lineSeparator) else ""
    }
}
