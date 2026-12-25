@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.isVisible
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive morphing loading indicator. Uses [ContainedLoadingIndicator] when
 * [contained] is true (e.g., over video frames) to prevent Mini-LED local-dimming bloom.
 */
@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    contained: Boolean = false
) {
    if (contained) {
        ContainedLoadingIndicator(
            modifier = modifier.size(56.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
            indicatorColor = MaterialTheme.colorScheme.primary
        )
    } else {
        LoadingIndicator(
            modifier = modifier.size(48.dp),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Android View host for [ExpressiveLoadingIndicator] that halts composition when hidden.
 */
@SuppressLint("ViewConstructor")
internal class ExpressiveSpinnerView(
    context: Context,
    private val contained: Boolean = false
) : FrameLayout(context) {
    private var active by mutableStateOf(false)

    init {
        val composeView = ComposeView(context).apply {
            setContent {
                CoveTheme {
                    if (active) {
                        ExpressiveLoadingIndicator(contained = contained)
                    }
                }
            }
        }
        addView(composeView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        updateActiveState()
    }

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        updateActiveState()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateActiveState()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateActiveState()
    }

    override fun onDetachedFromWindow() {
        active = false
        super.onDetachedFromWindow()
    }

    private fun updateActiveState() {
        active = isAttachedToWindow && isVisible
    }
}
