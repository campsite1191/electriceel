package com.campsite1191.cove.ui.modern.common

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campsite1191.cove.R
import kotlin.math.max
import kotlin.math.min

/**
 * Lists that scroll under a title fade out at the top and bottom edges instead of being cut.
 */
class EdgeFade(private val length: Int) : RecyclerView.ItemDecoration() {
    private val paint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }

    // The edges the shaders were made for
    private var shaderTop = -1
    private var shaderBottom = -1
    private var top: LinearGradient? = null
    private var bottom: LinearGradient? = null
    private var edgeTop = 0
    private var edgeBottom = 0
    private var fadesTop = false
    private var fadesBottom = false
    private var layer = -1

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        layer = if (findCutEdges(parent)) {
            canvas.saveLayer(0f, 0f, parent.width.toFloat(), parent.height.toFloat(), null)
        } else {
            -1
        }
    }

    override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val savedLayer = layer
        layer = -1

        if (savedLayer == -1 || canvas.saveCount <= savedLayer) {
            return
        }

        updateShaders()

        if (fadesTop) {
            paint.shader = top
            canvas.drawRect(0f, edgeTop.toFloat(), parent.width.toFloat(), (edgeTop + length).toFloat(), paint)
        }

        if (fadesBottom) {
            paint.shader = bottom
            canvas.drawRect(0f, (edgeBottom - length).toFloat(), parent.width.toFloat(), edgeBottom.toFloat(), paint)
        }

        canvas.restoreToCount(savedLayer)
    }

    private fun findCutEdges(parent: RecyclerView): Boolean {
        val count = parent.childCount
        val adapter = parent.adapter ?: return false

        if (count == 0) {
            return false
        }

        val clipToPadding = parent.clipToPadding
        edgeTop = if (clipToPadding) parent.paddingTop else 0
        edgeBottom = parent.height - if (clipToPadding) parent.paddingBottom else 0

        val reversed = (parent.layoutManager as? LinearLayoutManager)?.reverseLayout == true
        val lastPosition = adapter.itemCount - 1
        val topEnd = if (reversed) lastPosition else 0
        val bottomEnd = if (reversed) 0 else lastPosition
        var highest = Int.MAX_VALUE
        var lowest = Int.MIN_VALUE
        var hasTopEnd = false
        var hasBottomEnd = false

        for (i in 0 until count) {
            val child = parent.getChildAt(i)
            highest = min(highest, child.top)
            lowest = max(lowest, child.bottom)
            val position = parent.getChildAdapterPosition(child)
            hasTopEnd = hasTopEnd || position == topEnd
            hasBottomEnd = hasBottomEnd || position == bottomEnd
        }

        val slop = length / 4
        fadesTop = highest < edgeTop - slop || !hasTopEnd
        fadesBottom = lowest > edgeBottom + slop || !hasBottomEnd
        return fadesTop || fadesBottom
    }

    private fun updateShaders() {
        if (shaderTop == edgeTop && shaderBottom == edgeBottom) {
            return
        }

        shaderTop = edgeTop
        shaderBottom = edgeBottom
        top = LinearGradient(
            0f,
            edgeTop.toFloat(),
            0f,
            (edgeTop + length).toFloat(),
            Color.BLACK,
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        bottom = LinearGradient(
            0f,
            (edgeBottom - length).toFloat(),
            0f,
            edgeBottom.toFloat(),
            Color.TRANSPARENT,
            Color.BLACK,
            Shader.TileMode.CLAMP
        )
    }

    companion object {
        /**
         * Adds the fade to every list inside the view (once per list).
         */
        fun attachAll(view: View, length: Int) {
            when (view) {
                is RecyclerView -> {
                    if (view.getTag(R.id.edge_fade) == null) {
                        view.setTag(R.id.edge_fade, true)
                        view.isVerticalFadingEdgeEnabled = false
                        view.addItemDecoration(EdgeFade(length))
                    }
                }

                is ViewGroup -> {
                    for (i in 0 until view.childCount) {
                        attachAll(view.getChildAt(i), length)
                    }
                }
            }
        }
    }
}
