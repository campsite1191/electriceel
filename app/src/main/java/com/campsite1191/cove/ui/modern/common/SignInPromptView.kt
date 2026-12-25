@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.tv.material3.ExperimentalTvMaterial3Api::class
)

package com.campsite1191.cove.ui.modern.common

import android.content.Context
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button as TvButton
import androidx.tv.material3.ButtonDefaults as TvButtonDefaults
import androidx.tv.material3.Text as TvText
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.compose.CoveTheme

internal class SignInPromptView(
    context: Context,
    message: String,
    actionText: String,
    onAction: () -> Unit
) : FrameLayout(context) {
    private val focusState = SignInPromptFocusState()

    init {
        val composeView = ComposeView(context).apply {
            setContent {
                CoveTheme {
                    SignInPromptContent(message, actionText, onAction, focusState)
                }
            }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun requestActionFocus() {
        focusState.shouldRequestActionFocus = true
    }
}

private class SignInPromptFocusState {
    val actionRequester = FocusRequester()
    var shouldRequestActionFocus by mutableStateOf(false)
}

@Composable
private fun SignInPromptContent(
    message: String,
    actionText: String,
    onAction: () -> Unit,
    focusState: SignInPromptFocusState
) {
    val motionScheme = MaterialTheme.motionScheme
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "signInPromptAlpha"
    )
    val entranceScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.96f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "signInPromptScale"
    )

    LaunchedEffect(Unit) {
        visible = true
    }

    LaunchedEffect(focusState.shouldRequestActionFocus) {
        if (!focusState.shouldRequestActionFocus) {
            return@LaunchedEffect
        }

        repeat(15) {
            try {
                focusState.actionRequester.requestFocus()
                focusState.shouldRequestActionFocus = false
                return@LaunchedEffect
            } catch (e: IllegalStateException) {
                withFrameNanos { }
            }
        }

        focusState.shouldRequestActionFocus = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = entranceScale
                scaleY = entranceScale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        Surface(
            shape = MaterialShapes.Circle.toShape(),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
            Box(
                modifier = Modifier.defaultMinSize(minWidth = 88.dp, minHeight = 88.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_account_circle),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.defaultMinSize(minWidth = 52.dp, minHeight = 52.dp)
                )
            }
        }

        Text(
            text = message,
            modifier = Modifier.widthIn(max = 560.dp),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        SignInAction(actionText, onAction, focusState.actionRequester)
    }
}

@Composable
private fun SignInAction(
    text: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester
) {
    val colorScheme = MaterialTheme.colorScheme
    TvButton(
        onClick = onClick,
        modifier = Modifier
            .focusRequester(focusRequester)
            .defaultMinSize(minWidth = 180.dp, minHeight = 60.dp),
        shape = TvButtonDefaults.shape(shape = MaterialTheme.shapes.extraLarge),
        colors = TvButtonDefaults.colors(
            containerColor = colorScheme.primary,
            contentColor = colorScheme.onPrimary,
            focusedContainerColor = colorScheme.inverseSurface,
            focusedContentColor = colorScheme.inverseOnSurface
        ),
        scale = TvButtonDefaults.scale(focusedScale = 1.05f),
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        TvText(
            text = text,
            style = MaterialTheme.typography.labelLargeEmphasized
        )
    }
}
