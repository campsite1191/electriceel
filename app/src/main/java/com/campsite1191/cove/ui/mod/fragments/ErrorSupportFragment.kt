/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.campsite1191.cove.ui.mod.fragments

import android.graphics.Paint
import android.graphics.Paint.FontMetricsInt
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.leanback.R
import androidx.leanback.app.BrandedSupportFragment

/**
 * A fragment for displaying an error indication.
 */
open class ErrorSupportFragment : BrandedSupportFragment() {

    private var mErrorFrame: ViewGroup? = null
    private var mImageView: ImageView? = null
    private var mTextView: TextView? = null
    private var mButton: Button? = null
    private var mDrawable: Drawable? = null
    private var mMessage: CharSequence? = null
    private var mButtonText: String? = null
    private var mButtonClickListener: View.OnClickListener? = null
    private var mBackgroundDrawable: Drawable? = null
    private var mIsBackgroundTranslucent = true

    /**
     * Sets the default background.
     *
     * @param translucent True to set a translucent background.
     */
    fun setDefaultBackground(translucent: Boolean) {
        mBackgroundDrawable = null
        mIsBackgroundTranslucent = translucent
        updateBackground()
        updateMessage()
    }

    /**
     * Returns true if the background is translucent.
     */
    fun isBackgroundTranslucent(): Boolean {
        return mIsBackgroundTranslucent
    }

    /**
     * Sets a drawable for the fragment background.
     *
     * @param drawable The drawable used for the background.
     */
    fun setBackgroundDrawable(drawable: Drawable?) {
        mBackgroundDrawable = drawable
        if (drawable != null) {
            val opacity = drawable.opacity
            mIsBackgroundTranslucent = opacity == PixelFormat.TRANSLUCENT || opacity == PixelFormat.TRANSPARENT
        }
        updateBackground()
        updateMessage()
    }

    /**
     * Returns the background drawable.  May be null if a default is used.
     */
    fun getBackgroundDrawable(): Drawable? {
        return mBackgroundDrawable
    }

    /**
     * Sets the drawable to be used for the error image.
     *
     * @param drawable The drawable used for the error image.
     */
    fun setImageDrawable(drawable: Drawable?) {
        mDrawable = drawable
        updateImageDrawable()
    }

    /**
     * Returns the drawable used for the error image.
     */
    fun getImageDrawable(): Drawable? {
        return mDrawable
    }

    /**
     * Sets the error message.
     *
     * @param message The error message.
     */
    fun setMessage(message: CharSequence?) {
        mMessage = message
        updateMessage()
    }

    /**
     * Returns the error message.
     */
    fun getMessage(): CharSequence? {
        return mMessage
    }

    /**
     * Sets the button text.
     *
     * @param text The button text.
     */
    fun setButtonText(text: String?) {
        mButtonText = text
        updateButton()
    }

    /**
     * Returns the button text.
     */
    fun getButtonText(): String? {
        return mButtonText
    }

    /**
     * Set the button click listener.
     *
     * @param clickListener The click listener for the button.
     */
    fun setButtonClickListener(clickListener: View.OnClickListener?) {
        mButtonClickListener = clickListener
        updateButton()
    }

    /**
     * Returns the button click listener.
     */
    fun getButtonClickListener(): View.OnClickListener? {
        return mButtonClickListener
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.lb_error_fragment, container, false)

        val errorFrame: ViewGroup = root.findViewById(R.id.error_frame)
        mErrorFrame = errorFrame
        updateBackground()

        installTitleView(inflater, errorFrame, savedInstanceState)

        val imageView: ImageView = root.findViewById(R.id.image)
        mImageView = imageView
        updateImageDrawable()

        val textView: TextView = root.findViewById(R.id.message)
        mTextView = textView
        updateMessage()

        val button: Button = root.findViewById(R.id.button)
        mButton = button
        updateButton()

        val metrics = getFontMetricsInt(textView)
        val underImageBaselineMargin = root.resources.getDimensionPixelSize(
            R.dimen.lb_error_under_image_baseline_margin
        )
        setTopMargin(textView, underImageBaselineMargin + metrics.ascent)

        val underMessageBaselineMargin = root.resources.getDimensionPixelSize(
            R.dimen.lb_error_under_message_baseline_margin
        )
        setTopMargin(button, underMessageBaselineMargin - metrics.descent)

        return root
    }

    private fun updateBackground() {
        val errorFrame = mErrorFrame ?: return
        val backgroundDrawable = mBackgroundDrawable
        if (backgroundDrawable != null) {
            errorFrame.background = backgroundDrawable
        } else {
            errorFrame.setBackgroundColor(
                errorFrame.resources.getColor(
                    if (mIsBackgroundTranslucent) R.color.lb_error_background_color_translucent
                    else R.color.lb_error_background_color_opaque
                )
            )
        }
    }

    private fun updateMessage() {
        val textView = mTextView ?: return
        textView.text = mMessage
        textView.visibility = if (TextUtils.isEmpty(mMessage)) View.GONE else View.VISIBLE
    }

    private fun updateImageDrawable() {
        val imageView = mImageView ?: return
        imageView.setImageDrawable(mDrawable)
        imageView.visibility = if (mDrawable == null) View.GONE else View.VISIBLE
    }

    private fun updateButton() {
        val button = mButton ?: return
        button.text = mButtonText
        button.setOnClickListener(mButtonClickListener)
        button.visibility = if (TextUtils.isEmpty(mButtonText)) View.GONE else View.VISIBLE
        // MOD: don't autofocus (header menu will be collapsed).
        //button.requestFocus();
    }

    override fun onStart() {
        super.onStart()
        // MOD: don't autofocus (header menu will be collapsed).
        //mErrorFrame.requestFocus();
    }

    private companion object {
        private fun getFontMetricsInt(textView: TextView): FontMetricsInt {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.textSize = textView.textSize
            paint.typeface = textView.typeface
            return paint.fontMetricsInt
        }

        private fun setTopMargin(textView: TextView, topMargin: Int) {
            val lp = textView.layoutParams as ViewGroup.MarginLayoutParams
            lp.topMargin = topMargin
            textView.layoutParams = lp
        }
    }
}
