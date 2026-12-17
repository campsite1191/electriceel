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

package com.stfalcon.chatkit.commons

import android.content.Context
import android.content.res.Resources
import android.content.res.TypedArray
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.AttributeSet
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorRes
import androidx.annotation.DimenRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.stfalcon.chatkit.R

/**
 * Base class for chat component styles
 */
abstract class Style protected constructor(
    context: Context,
    attrs: AttributeSet?
) {
    @JvmField
    protected var context: Context = context

    @JvmField
    protected var resources: Resources = context.resources

    @JvmField
    protected var attrs: AttributeSet? = attrs

    protected fun getSystemAccentColor(): Int =
        getSystemColor(if (Build.VERSION.SDK_INT >= 21) android.R.attr.colorAccent else R.attr.colorAccent)

    protected fun getSystemPrimaryColor(): Int =
        getSystemColor(if (Build.VERSION.SDK_INT >= 21) android.R.attr.colorPrimary else R.attr.colorPrimary)

    protected fun getSystemPrimaryDarkColor(): Int =
        getSystemColor(if (Build.VERSION.SDK_INT >= 21) android.R.attr.colorPrimaryDark else R.attr.colorPrimaryDark)

    protected fun getSystemPrimaryTextColor(): Int =
        getSystemColor(android.R.attr.textColorPrimary)

    protected fun getSystemHintColor(): Int =
        getSystemColor(android.R.attr.textColorHint)

    protected fun getSystemColor(@AttrRes attr: Int): Int {
        val typedValue = TypedValue()

        val a: TypedArray = context.obtainStyledAttributes(typedValue.data, intArrayOf(attr))
        // MOD: Invisible link fix on old devices (provide the default color)
        val color = a.getColor(0, getColor(R.color.dark_red))
        a.recycle()

        return color
    }

    protected fun getDimension(@DimenRes dimen: Int): Int =
        resources.getDimensionPixelSize(dimen)

    protected fun getColor(@ColorRes color: Int): Int =
        ContextCompat.getColor(context, color)

    protected fun getDrawable(@DrawableRes drawable: Int): Drawable? =
        ContextCompat.getDrawable(context, drawable)

    protected fun getVectorDrawable(@DrawableRes drawable: Int): Drawable =
        ContextCompat.getDrawable(context, drawable)!!
}
