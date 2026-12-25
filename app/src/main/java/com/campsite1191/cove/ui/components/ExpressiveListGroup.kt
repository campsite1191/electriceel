@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class SegmentRadii(val top: Dp, val bottom: Dp)

internal data class SegmentedPosition(val indexInGroup: Int, val groupSize: Int)

internal fun segmentedCornerRadii(index: Int, count: Int, focused: Boolean): SegmentRadii {
    if (focused || count <= 1) {
        return SegmentRadii(top = 20.dp, bottom = 20.dp)
    }
    return when (index) {
        0 -> SegmentRadii(top = 20.dp, bottom = 4.dp)
        count - 1 -> SegmentRadii(top = 4.dp, bottom = 20.dp)
        else -> SegmentRadii(top = 4.dp, bottom = 4.dp)
    }
}

/**
 * Computes [SegmentedPosition] for each item in [items], splitting into new visual card groups
 * whenever [isDivider] returns true (dividers receive `null`).
 */
internal fun <T> partitionSegmentedGroups(
    items: List<T>,
    isDivider: (T) -> Boolean
): List<SegmentedPosition?> {
    val result = MutableList<SegmentedPosition?>(items.size) { null }
    var groupStart = -1
    fun flush(endExclusive: Int) {
        if (groupStart < 0) return
        val size = endExclusive - groupStart
        for (i in groupStart until endExclusive) {
            result[i] = SegmentedPosition(i - groupStart, size)
        }
        groupStart = -1
    }
    for (i in items.indices) {
        if (isDivider(items[i])) {
            flush(i)
        } else if (groupStart < 0) {
            groupStart = i
        }
    }
    flush(items.size)
    return result
}

@Composable
internal fun ExpressiveSegmentedRow(
    title: String,
    indexInGroup: Int,
    groupSize: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onFocused: ((Boolean) -> Unit)? = null,
    leadingContent: (@Composable (focused: Boolean) -> Unit)? = null,
    trailingContent: (@Composable (focused: Boolean) -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var focused by remember { mutableStateOf(false) }

    val targetRadii = segmentedCornerRadii(indexInGroup, groupSize, focused)
    val topRadius by animateDpAsState(
        targetValue = targetRadii.top,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "segmentTopRadius"
    )
    val bottomRadius by animateDpAsState(
        targetValue = targetRadii.bottom,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "segmentBottomRadius"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.015f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "segmentScale"
    )
    val container by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseSurface
            selected -> colorScheme.secondaryContainer
            else -> colorScheme.surfaceContainer
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "segmentContainer"
    )
    val content by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseOnSurface
            selected -> colorScheme.onSecondaryContainer
            else -> colorScheme.onSurface
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "segmentContent"
    )
    val summaryColor = when {
        focused -> colorScheme.inverseOnSurface.copy(alpha = 0.78f)
        !enabled -> colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        else -> colorScheme.onSurfaceVariant
    }

    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(container)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                onFocused?.invoke(it.isFocused)
            }
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (leadingContent != null) {
            Box(contentAlignment = Alignment.Center) {
                leadingContent(focused)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (focused || selected) {
                    MaterialTheme.typography.titleMediumEmphasized
                } else {
                    MaterialTheme.typography.titleMedium
                },
                color = if (enabled) content else content.copy(alpha = 0.45f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!summary.isNullOrEmpty()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = summaryColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (trailingContent != null) {
            Box(contentAlignment = Alignment.Center) {
                trailingContent(focused)
            }
        }
    }
}
