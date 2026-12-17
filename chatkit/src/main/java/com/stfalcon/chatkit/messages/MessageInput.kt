/*******************************************************************************
 * Copyright 2016 stfalcon.com
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *******************************************************************************/

package com.stfalcon.chatkit.messages

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.RelativeLayout
import android.widget.Space
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.stfalcon.chatkit.R
import java.lang.reflect.Field

/**
 * Component for input outcoming messages
 */
open class MessageInput @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr),
    View.OnClickListener, TextWatcher, View.OnFocusChangeListener {

    protected lateinit var messageInput: EditText

    protected lateinit var messageSendButton: ImageButton

    protected lateinit var attachmentButton: ImageButton

    protected lateinit var sendButtonSpace: Space

    protected lateinit var attachmentButtonSpace: Space

    private var input: CharSequence? = null
    private var inputListener: InputListener? = null
    private var attachmentsListener: AttachmentsListener? = null
    private var isTyping = false
    private var typingListener: TypingListener? = null
    private var delayTypingStatusMillis = 0
    private val typingTimerRunnable = Runnable {
        if (isTyping) {
            isTyping = false
            typingListener?.onStopTyping()
        }
    }
    private var lastFocus = false

    init {
        initialize(context)
        if (attrs != null) {
            applyInputStyle(context, attrs)
        }
    }

    /**
     * Sets callback for 'submit' button.
     *
     * @param inputListener input callback
     */
    fun setInputListener(inputListener: InputListener?) {
        this.inputListener = inputListener
    }

    /**
     * Sets callback for 'add' button.
     *
     * @param attachmentsListener input callback
     */
    fun setAttachmentsListener(attachmentsListener: AttachmentsListener?) {
        this.attachmentsListener = attachmentsListener
    }

    /**
     * Returns EditText for messages input
     *
     * @return EditText
     */
    fun getInputEditText(): EditText = messageInput

    /**
     * Returns `submit` button
     *
     * @return ImageButton
     */
    fun getButton(): ImageButton = messageSendButton

    override fun onClick(view: View) {
        val id = view.id
        if (id == R.id.messageSendButton) {
            val isSubmitted = onSubmit()
            if (isSubmitted) {
                messageInput.setText("")
            }
            removeCallbacks(typingTimerRunnable)
            post(typingTimerRunnable)
        } else if (id == R.id.attachmentButton) {
            onAddAttachments()
        }
    }

    /**
     * This method is called to notify you that, within s,
     * the count characters beginning at start have just replaced old text that had length before
     */
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        input = s
        messageSendButton.isEnabled = (input?.length ?: 0) > 0
        if (s != null && s.isNotEmpty()) {
            if (!isTyping) {
                isTyping = true
                typingListener?.onStartTyping()
            }
            removeCallbacks(typingTimerRunnable)
            postDelayed(typingTimerRunnable, delayTypingStatusMillis.toLong())
        }
    }

    /**
     * This method is called to notify you that, within s,
     * the count characters beginning at start are about to be replaced by new text with length after.
     */
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
        // do nothing
    }

    /**
     * This method is called to notify you that, somewhere within s, the text has been changed.
     */
    override fun afterTextChanged(s: Editable?) {
        // do nothing
    }

    override fun onFocusChange(v: View, hasFocus: Boolean) {
        if (lastFocus && !hasFocus && typingListener != null) {
            typingListener?.onStopTyping()
        }
        lastFocus = hasFocus
    }

    private fun onSubmit(): Boolean {
        return inputListener?.onSubmit(input) == true
    }

    private fun onAddAttachments() {
        attachmentsListener?.onAddAttachments()
    }

    private fun applyInputStyle(context: Context, attrs: AttributeSet) {
        val style = MessageInputStyle.parse(context, attrs)

        messageInput.maxLines = style.getInputMaxLines()
        messageInput.hint = style.getInputHint()
        messageInput.setText(style.getInputText())
        messageInput.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.getInputTextSize().toFloat())
        messageInput.setTextColor(style.getInputTextColor())
        messageInput.setHintTextColor(style.getInputHintColor())
        ViewCompat.setBackground(messageInput, style.getInputBackground())
        setCursor(style.getInputCursorDrawable())

        attachmentButton.visibility = if (style.showAttachmentButton()) View.VISIBLE else View.GONE
        attachmentButton.setImageDrawable(style.getAttachmentButtonIcon())
        attachmentButton.layoutParams?.let {
            it.width = style.getAttachmentButtonWidth()
            it.height = style.getAttachmentButtonHeight()
        }
        ViewCompat.setBackground(attachmentButton, style.getAttachmentButtonBackground())

        attachmentButtonSpace.visibility = if (style.showAttachmentButton()) View.VISIBLE else View.GONE
        attachmentButtonSpace.layoutParams?.let {
            it.width = style.getAttachmentButtonMargin()
        }

        messageSendButton.setImageDrawable(style.getInputButtonIcon())
        messageSendButton.layoutParams?.let {
            it.width = style.getInputButtonWidth()
            it.height = style.getInputButtonHeight()
        }
        ViewCompat.setBackground(messageSendButton, style.getInputButtonBackground())
        sendButtonSpace.layoutParams?.let {
            it.width = style.getInputButtonMargin()
        }

        if (paddingLeft == 0 &&
            paddingRight == 0 &&
            paddingTop == 0 &&
            paddingBottom == 0
        ) {
            setPadding(
                style.getInputDefaultPaddingLeft(),
                style.getInputDefaultPaddingTop(),
                style.getInputDefaultPaddingRight(),
                style.getInputDefaultPaddingBottom()
            )
        }
        delayTypingStatusMillis = style.getDelayTypingStatus()
    }

    private fun initialize(context: Context) {
        inflate(context, R.layout.view_message_input, this)

        messageInput = findViewById(R.id.messageInput)
        messageSendButton = findViewById(R.id.messageSendButton)
        attachmentButton = findViewById(R.id.attachmentButton)
        sendButtonSpace = findViewById(R.id.sendButtonSpace)
        attachmentButtonSpace = findViewById(R.id.attachmentButtonSpace)

        messageSendButton.setOnClickListener(this)
        attachmentButton.setOnClickListener(this)
        messageInput.addTextChangedListener(this)
        messageInput.setText("")
        messageInput.setOnFocusChangeListener(this)
    }

    private fun setCursor(drawable: Drawable?) {
        if (drawable == null) return

        try {
            val drawableResField: Field = TextView::class.java.getDeclaredField("mCursorDrawableRes")
            drawableResField.isAccessible = true

            val drawableFieldOwner: Any
            val drawableFieldClass: Class<*>
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.JELLY_BEAN) {
                drawableFieldOwner = messageInput
                drawableFieldClass = TextView::class.java
            } else {
                val editorField = TextView::class.java.getDeclaredField("mEditor")
                editorField.isAccessible = true
                drawableFieldOwner = editorField.get(messageInput)
                drawableFieldClass = drawableFieldOwner.javaClass
            }
            val drawableField = drawableFieldClass.getDeclaredField("mCursorDrawable")
            drawableField.isAccessible = true
            drawableField.set(drawableFieldOwner, arrayOf(drawable, drawable))
        } catch (ignored: Exception) {
        }
    }

    fun setTypingListener(typingListener: TypingListener?) {
        this.typingListener = typingListener
    }

    /**
     * Interface definition for a callback to be invoked when user pressed 'submit' button
     */
    fun interface InputListener {
        /**
         * Fires when user presses 'send' button.
         *
         * @param input input entered by user
         * @return if input text is valid, you must return `true` and input will be cleared, otherwise return false.
         */
        fun onSubmit(input: CharSequence?): Boolean
    }

    /**
     * Interface definition for a callback to be invoked when user presses 'add' button
     */
    fun interface AttachmentsListener {
        /**
         * Fires when user presses 'add' button.
         */
        fun onAddAttachments()
    }

    /**
     * Interface definition for a callback to be invoked when user typing
     */
    interface TypingListener {
        /**
         * Fires when user presses start typing
         */
        fun onStartTyping()

        /**
         * Fires when user presses stop typing
         */
        fun onStopTyping()
    }
}
