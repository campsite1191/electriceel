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

package com.stfalcon.chatkit.utils

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.appcompat.widget.AppCompatImageView

/**
 * ImageView with mask what described with Bézier Curves
 */
open class ShapeImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {

    private var path: Path? = null

    init {
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        path = Path().apply {
            val halfWidth = w / 2f
            val firstParam = w * 0.1f
            val secondParam = w * 0.8875f

            // Bézier Curves
            moveTo(halfWidth, w.toFloat())
            cubicTo(firstParam, w.toFloat(), 0f, secondParam, 0f, halfWidth)
            cubicTo(0f, firstParam, firstParam, 0f, halfWidth, 0f)
            cubicTo(secondParam, 0f, w.toFloat(), firstParam, w.toFloat(), halfWidth)
            cubicTo(w.toFloat(), secondParam, secondParam, w.toFloat(), halfWidth, w.toFloat())
            close()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val path = path
        if (path == null || path.isEmpty) {
            super.onDraw(canvas)
            return
        }

        val saveCount = canvas.save()
        canvas.clipPath(path)
        super.onDraw(canvas)
        canvas.restoreToCount(saveCount)
    }
}
