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
import android.content.res.ColorStateList
import android.content.res.TypedArray
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.graphics.drawable.DrawableCompat
import com.stfalcon.chatkit.R
import com.stfalcon.chatkit.commons.Style

/**
 * Style for MessageInputStyle customization by xml attributes
 */
internal class MessageInputStyle private constructor(
    context: Context,
    attrs: AttributeSet?
) : Style(context, attrs) {

    private var showAttachmentButton = false

    private var attachmentButtonBackground = 0
    private var attachmentButtonDefaultBgColor = 0
    private var attachmentButtonDefaultBgPressedColor = 0
    private var attachmentButtonDefaultBgDisabledColor = 0

    private var attachmentButtonIcon = 0
    private var attachmentButtonDefaultIconColor = 0
    private var attachmentButtonDefaultIconPressedColor = 0
    private var attachmentButtonDefaultIconDisabledColor = 0

    private var attachmentButtonWidth = 0
    private var attachmentButtonHeight = 0
    private var attachmentButtonMargin = 0

    private var inputButtonBackground = 0
    private var inputButtonDefaultBgColor = 0
    private var inputButtonDefaultBgPressedColor = 0
    private var inputButtonDefaultBgDisabledColor = 0

    private var inputButtonIcon = 0
    private var inputButtonDefaultIconColor = 0
    private var inputButtonDefaultIconPressedColor = 0
    private var inputButtonDefaultIconDisabledColor = 0

    private var inputButtonWidth = 0
    private var inputButtonHeight = 0
    private var inputButtonMargin = 0

    private var inputMaxLines = 0
    private var inputHint: String? = null
    private var inputText: String? = null

    private var inputTextSize = 0
    private var inputTextColor = 0
    private var inputHintColor = 0

    private var inputBackground: Drawable? = null
    private var inputCursorDrawable: Drawable? = null

    private var inputDefaultPaddingLeft = 0
    private var inputDefaultPaddingRight = 0
    private var inputDefaultPaddingTop = 0
    private var inputDefaultPaddingBottom = 0

    private var delayTypingStatus = 0

    companion object {
        private const val DEFAULT_MAX_LINES = 5
        private const val DEFAULT_DELAY_TYPING_STATUS = 1500

        @JvmStatic
        fun parse(context: Context, attrs: AttributeSet?): MessageInputStyle {
            val style = MessageInputStyle(context, attrs)
            val typedArray: TypedArray =
                context.obtainStyledAttributes(attrs, R.styleable.MessageInput)

            style.showAttachmentButton =
                typedArray.getBoolean(R.styleable.MessageInput_showAttachmentButton, false)

            style.attachmentButtonBackground =
                typedArray.getResourceId(R.styleable.MessageInput_attachmentButtonBackground, -1)
            style.attachmentButtonDefaultBgColor = typedArray.getColor(
                R.styleable.MessageInput_attachmentButtonDefaultBgColor,
                style.getColor(R.color.white_four)
            )
            style.attachmentButtonDefaultBgPressedColor = typedArray.getColor(
                R.styleable.MessageInput_attachmentButtonDefaultBgPressedColor,
                style.getColor(R.color.white_five)
            )
            style.attachmentButtonDefaultBgDisabledColor = typedArray.getColor(
                R.styleable.MessageInput_attachmentButtonDefaultBgDisabledColor,
                style.getColor(R.color.transparent)
            )

            style.attachmentButtonIcon =
                typedArray.getResourceId(R.styleable.MessageInput_attachmentButtonIcon, -1)
            style.attachmentButtonDefaultIconColor = typedArray.getColor(
                R.styleable.MessageInput_attachmentButtonDefaultIconColor,
                style.getColor(R.color.cornflower_blue_two)
            )
            style.attachmentButtonDefaultIconPressedColor = typedArray.getColor(
                R.styleable.MessageInput_attachmentButtonDefaultIconPressedColor,
                style.getColor(R.color.cornflower_blue_two_dark)
            )
            style.attachmentButtonDefaultIconDisabledColor = typedArray.getColor(
                R.styleable.MessageInput_attachmentButtonDefaultIconDisabledColor,
                style.getColor(R.color.cornflower_blue_light_40)
            )

            style.attachmentButtonWidth = typedArray.getDimensionPixelSize(
                R.styleable.MessageInput_attachmentButtonWidth,
                style.getDimension(R.dimen.input_button_width)
            )
            style.attachmentButtonHeight = typedArray.getDimensionPixelSize(
                R.styleable.MessageInput_attachmentButtonHeight,
                style.getDimension(R.dimen.input_button_height)
            )
            style.attachmentButtonMargin = typedArray.getDimensionPixelSize(
                R.styleable.MessageInput_attachmentButtonMargin,
                style.getDimension(R.dimen.input_button_margin)
            )

            style.inputButtonBackground =
                typedArray.getResourceId(R.styleable.MessageInput_inputButtonBackground, -1)
            style.inputButtonDefaultBgColor = typedArray.getColor(
                R.styleable.MessageInput_inputButtonDefaultBgColor,
                style.getColor(R.color.cornflower_blue_two)
            )
            style.inputButtonDefaultBgPressedColor = typedArray.getColor(
                R.styleable.MessageInput_inputButtonDefaultBgPressedColor,
                style.getColor(R.color.cornflower_blue_two_dark)
            )
            style.inputButtonDefaultBgDisabledColor = typedArray.getColor(
                R.styleable.MessageInput_inputButtonDefaultBgDisabledColor,
                style.getColor(R.color.white_four)
            )

            style.inputButtonIcon =
                typedArray.getResourceId(R.styleable.MessageInput_inputButtonIcon, -1)
            style.inputButtonDefaultIconColor = typedArray.getColor(
                R.styleable.MessageInput_inputButtonDefaultIconColor,
                style.getColor(R.color.white)
            )
            style.inputButtonDefaultIconPressedColor = typedArray.getColor(
                R.styleable.MessageInput_inputButtonDefaultIconPressedColor,
                style.getColor(R.color.white)
            )
            style.inputButtonDefaultIconDisabledColor = typedArray.getColor(
                R.styleable.MessageInput_inputButtonDefaultIconDisabledColor,
                style.getColor(R.color.warm_grey)
            )

            style.inputButtonWidth = typedArray.getDimensionPixelSize(
                R.styleable.MessageInput_inputButtonWidth,
                style.getDimension(R.dimen.input_button_width)
            )
            style.inputButtonHeight = typedArray.getDimensionPixelSize(
                R.styleable.MessageInput_inputButtonHeight,
                style.getDimension(R.dimen.input_button_height)
            )
            style.inputButtonMargin = typedArray.getDimensionPixelSize(
                R.styleable.MessageInput_inputButtonMargin,
                style.getDimension(R.dimen.input_button_margin)
            )

            style.inputMaxLines =
                typedArray.getInt(R.styleable.MessageInput_inputMaxLines, DEFAULT_MAX_LINES)
            style.inputHint = typedArray.getString(R.styleable.MessageInput_inputHint)
            style.inputText = typedArray.getString(R.styleable.MessageInput_inputText)

            style.inputTextSize = typedArray.getDimensionPixelSize(
                R.styleable.MessageInput_inputTextSize,
                style.getDimension(R.dimen.input_text_size)
            )
            style.inputTextColor = typedArray.getColor(
                R.styleable.MessageInput_inputTextColor,
                style.getColor(R.color.dark_grey_two)
            )
            style.inputHintColor = typedArray.getColor(
                R.styleable.MessageInput_inputHintColor,
                style.getColor(R.color.warm_grey_three)
            )

            style.inputBackground = typedArray.getDrawable(R.styleable.MessageInput_inputBackground)
            style.inputCursorDrawable =
                typedArray.getDrawable(R.styleable.MessageInput_inputCursorDrawable)

            style.delayTypingStatus = typedArray.getInt(
                R.styleable.MessageInput_delayTypingStatus,
                DEFAULT_DELAY_TYPING_STATUS
            )

            typedArray.recycle()

            style.inputDefaultPaddingLeft = style.getDimension(R.dimen.input_padding_left)
            style.inputDefaultPaddingRight = style.getDimension(R.dimen.input_padding_right)
            style.inputDefaultPaddingTop = style.getDimension(R.dimen.input_padding_top)
            style.inputDefaultPaddingBottom = style.getDimension(R.dimen.input_padding_bottom)

            return style
        }
    }

    private fun getSelector(
        @ColorInt normalColor: Int,
        @ColorInt pressedColor: Int,
        @ColorInt disabledColor: Int,
        @DrawableRes shape: Int
    ): Drawable {
        val drawable = DrawableCompat.wrap(getVectorDrawable(shape)).mutate()
        DrawableCompat.setTintList(
            drawable,
            ColorStateList(
                arrayOf(
                    intArrayOf(android.R.attr.state_enabled, -android.R.attr.state_pressed),
                    intArrayOf(android.R.attr.state_enabled, android.R.attr.state_pressed),
                    intArrayOf(-android.R.attr.state_enabled)
                ),
                intArrayOf(normalColor, pressedColor, disabledColor)
            )
        )
        return drawable
    }

    fun showAttachmentButton(): Boolean = showAttachmentButton

    fun getAttachmentButtonBackground(): Drawable? {
        return if (attachmentButtonBackground == -1) {
            getSelector(
                attachmentButtonDefaultBgColor,
                attachmentButtonDefaultBgPressedColor,
                attachmentButtonDefaultBgDisabledColor,
                R.drawable.mask
            )
        } else {
            getDrawable(attachmentButtonBackground)
        }
    }

    fun getAttachmentButtonIcon(): Drawable? {
        return if (attachmentButtonIcon == -1) {
            getSelector(
                attachmentButtonDefaultIconColor,
                attachmentButtonDefaultIconPressedColor,
                attachmentButtonDefaultIconDisabledColor,
                R.drawable.ic_add_attachment
            )
        } else {
            getDrawable(attachmentButtonIcon)
        }
    }

    fun getAttachmentButtonWidth(): Int = attachmentButtonWidth

    fun getAttachmentButtonHeight(): Int = attachmentButtonHeight

    fun getAttachmentButtonMargin(): Int = attachmentButtonMargin

    fun getInputButtonBackground(): Drawable? {
        return if (inputButtonBackground == -1) {
            getSelector(
                inputButtonDefaultBgColor,
                inputButtonDefaultBgPressedColor,
                inputButtonDefaultBgDisabledColor,
                R.drawable.mask
            )
        } else {
            getDrawable(inputButtonBackground)
        }
    }

    fun getInputButtonIcon(): Drawable? {
        return if (inputButtonIcon == -1) {
            getSelector(
                inputButtonDefaultIconColor,
                inputButtonDefaultIconPressedColor,
                inputButtonDefaultIconDisabledColor,
                R.drawable.ic_send
            )
        } else {
            getDrawable(inputButtonIcon)
        }
    }

    fun getInputButtonMargin(): Int = inputButtonMargin

    fun getInputButtonWidth(): Int = inputButtonWidth

    fun getInputButtonHeight(): Int = inputButtonHeight

    fun getInputMaxLines(): Int = inputMaxLines

    fun getInputHint(): String? = inputHint

    fun getInputText(): String? = inputText

    fun getInputTextSize(): Int = inputTextSize

    fun getInputTextColor(): Int = inputTextColor

    fun getInputHintColor(): Int = inputHintColor

    fun getInputBackground(): Drawable? = inputBackground

    fun getInputCursorDrawable(): Drawable? = inputCursorDrawable

    fun getInputDefaultPaddingLeft(): Int = inputDefaultPaddingLeft

    fun getInputDefaultPaddingRight(): Int = inputDefaultPaddingRight

    fun getInputDefaultPaddingTop(): Int = inputDefaultPaddingTop

    fun getInputDefaultPaddingBottom(): Int = inputDefaultPaddingBottom

    fun getDelayTypingStatus(): Int = delayTypingStatus
}
