package com.campsite1191.cove.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.model.errors.CategoryEmptyError
import com.campsite1191.cove.model.errors.ErrorData
import com.campsite1191.cove.model.errors.SignInError
import com.campsite1191.cove.util.ErrorMessages

/**
 * Empty, error and sign in states of a page, built from the error data of the presenters.
 */
internal object StatePage {
    /**
     * @param retry loads the page again, null to hide "Try again"
     */
    fun create(context: Context, parent: ViewGroup, data: ErrorData, retry: Runnable?): View {
        val action: Runnable = { data.onAction() }
        if (data is SignInError) {
            return SignInPromptView(context, data.message.orEmpty(), data.actionText.orEmpty(), data::onAction).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }

        val isEmptyState = data is CategoryEmptyError && isEmpty(data.error)
        val isErrorState = data is CategoryEmptyError && !isEmptyState
        val iconRes = if (isEmptyState) R.drawable.ic_video_library else R.drawable.ic_info
        val titleText: String
        val bodyText: String?
        val detailsText: String?
        val primaryLabel: String?
        val primaryAction: Runnable?
        val secondaryLabel: String?
        val secondaryAction: Runnable?

        if (isEmptyState) {
            titleText = context.getString(CommonR.string.nothing_found)
            bodyText = null
            detailsText = null
            primaryLabel = retry?.let { context.getString(CommonR.string.try_again) }
            primaryAction = retry
            secondaryLabel = null
            secondaryAction = null
        } else if (isErrorState) {
            val error = requireNotNull((data as CategoryEmptyError).error)
            val message = context.getString(CommonR.string.msg_cant_load_content).split("\n", limit = 2)
            titleText = trimEnd(message[0])
            bodyText = message.getOrNull(1)
            val described = ErrorMessages.describe(error)
            detailsText = if (described != null && described != error.message) {
                described
            } else {
                "${error.javaClass.simpleName}: ${error.message}"
            }
            primaryLabel = retry?.let { context.getString(CommonR.string.try_again) }
            primaryAction = retry
            secondaryLabel = data.actionText
            secondaryAction = action
        } else {
            titleText = data.message.orEmpty()
            bodyText = null
            detailsText = null
            primaryLabel = data.actionText
            primaryAction = action
            secondaryLabel = null
            secondaryAction = null
        }

        return StatePageView(
            context = context,
            iconRes = iconRes,
            isError = isErrorState,
            title = titleText,
            body = bodyText,
            details = detailsText,
            primaryLabel = primaryLabel,
            primaryAction = primaryAction,
            secondaryLabel = secondaryLabel,
            secondaryAction = secondaryAction
        ).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }

    /**
     * @return true if the page has an action and it took the focus
     */
    fun focus(page: View): Boolean {
        if (page is SignInPromptView) {
            page.requestActionFocus()
            return true
        }
        if (page is StatePageView) {
            page.requestActionFocus()
            return true
        }
        return false
    }

    private fun isEmpty(error: Throwable?): Boolean = error == null || ErrorMessages.isEmptyResult(error)

    private fun trimEnd(title: String): String = if (title.endsWith(".")) title.substring(0, title.length - 1) else title
}

@SuppressLint("ViewConstructor")
private class StatePageView(
    context: Context,
    iconRes: Int,
    isError: Boolean,
    title: String,
    body: String?,
    details: String?,
    primaryLabel: String?,
    primaryAction: Runnable?,
    secondaryLabel: String?,
    secondaryAction: Runnable?
) : FrameLayout(context) {
    private val focusRequester = FocusRequester()
    private var shouldRequestFocus by mutableStateOf(false)

    init {
        val composeView = ComposeView(context).apply {
            setContent {
                CoveTheme {
                    StatePageContent(
                        iconRes = iconRes,
                        isError = isError,
                        title = title,
                        body = body,
                        details = details,
                        primaryLabel = primaryLabel,
                        primaryAction = primaryAction,
                        secondaryLabel = secondaryLabel,
                        secondaryAction = secondaryAction,
                        focusRequester = focusRequester,
                        shouldRequestFocus = shouldRequestFocus,
                        onFocusHandled = { shouldRequestFocus = false }
                    )
                }
            }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun requestActionFocus() {
        shouldRequestFocus = true
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatePageContent(
    iconRes: Int,
    isError: Boolean,
    title: String,
    body: String?,
    details: String?,
    primaryLabel: String?,
    primaryAction: Runnable?,
    secondaryLabel: String?,
    secondaryAction: Runnable?,
    focusRequester: FocusRequester,
    shouldRequestFocus: Boolean,
    onFocusHandled: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "statePageAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.96f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "statePageScale"
    )

    LaunchedEffect(Unit) { visible = true }

    LaunchedEffect(shouldRequestFocus) {
        if (!shouldRequestFocus) return@LaunchedEffect
        repeat(15) {
            try {
                focusRequester.requestFocus()
                onFocusHandled()
                return@LaunchedEffect
            } catch (_: IllegalStateException) {
                withFrameNanos { }
            }
        }
        onFocusHandled()
    }

    val medallionShape = if (isError) MaterialShapes.SoftBurst.toShape() else MaterialShapes.Clover4Leaf.toShape()
    val medallionBg = if (isError) colorScheme.errorContainer else colorScheme.secondaryContainer
    val medallionFg = if (isError) colorScheme.onErrorContainer else colorScheme.onSecondaryContainer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Surface(
            shape = medallionShape,
            color = medallionBg,
            contentColor = medallionFg,
            modifier = Modifier.size(96.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = medallionFg,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 560.dp)
        )

        if (!body.isNullOrEmpty()) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 560.dp)
            )
        }

        if (!details.isNullOrEmpty()) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .padding(top = 2.dp)
            )
        }

        if ((!primaryLabel.isNullOrEmpty() && primaryAction != null) || (!secondaryLabel.isNullOrEmpty() && secondaryAction != null)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                if (!primaryLabel.isNullOrEmpty() && primaryAction != null) {
                    CovePillButton(
                        onClick = { primaryAction.run() },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 140.dp)
                            .heightIn(min = 44.dp)
                            .focusRequester(focusRequester),
                        shape = CircleShape,
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                        focusedContainerColor = colorScheme.inverseSurface,
                        focusedContentColor = colorScheme.inverseOnSurface,
                        focusedScale = 1.05f,
                        contentPadding = PaddingValues(horizontal = 24.dp)
                    ) {
                        Text(
                            text = primaryLabel.sentenceCase() ?: primaryLabel,
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
                if (!secondaryLabel.isNullOrEmpty() && secondaryAction != null) {
                    CovePillButton(
                        onClick = { secondaryAction.run() },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 140.dp)
                            .heightIn(min = 44.dp)
                            .then(if (primaryLabel.isNullOrEmpty() || primaryAction == null) Modifier.focusRequester(focusRequester) else Modifier),
                        shape = CircleShape,
                        containerColor = colorScheme.surfaceContainerHigh,
                        contentColor = colorScheme.onSurface,
                        focusedContainerColor = colorScheme.inverseSurface,
                        focusedContentColor = colorScheme.inverseOnSurface,
                        focusedScale = 1.05f,
                        contentPadding = PaddingValues(horizontal = 24.dp)
                    ) {
                        Text(
                            text = secondaryLabel.sentenceCase() ?: secondaryLabel,
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        }
    }
}
