@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.channel

import android.os.Bundle
import android.view.KeyEvent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.ui.components.CoveIconButton
import com.campsite1191.cove.ui.components.CovePillButton
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.ExpressiveLoadingIndicator
import com.campsite1191.cove.ui.navigation.DestinationHandle
import com.campsite1191.cove.ui.search.VoiceMic
import com.campsite1191.cove.util.Utils

class ChannelUploadsHandle internal constructor(private val controller: ChannelUploadsController) : DestinationHandle {
    override fun onKeyDown(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_DPAD_UP && controller.onUpKey()

    override fun onBackPressed(): Boolean = controller.onBackPressed()
}

@Composable
fun ChannelUploadsDestination(
    channelId: String?,
    playlistId: String?,
    onFinish: () -> Unit,
    onHandleAvailable: (ChannelUploadsHandle?) -> Unit = {}
) {
    val context = LocalContext.current
    val hostContext = remember(context) { Utils.findActivity(context) ?: context }
    val currentOnFinish = rememberUpdatedState(onFinish)
    val controller = remember(hostContext, channelId, playlistId) {
        ChannelUploadsController(hostContext).apply {
            presenter = ChannelUploadsEntryPoint.from(hostContext).also { it.setChannelIds(channelId, playlistId) }
            onCreate(Bundle())
        }
    }
    val handle = remember(controller) { ChannelUploadsHandle(controller) }
    val currentOnHandle = rememberUpdatedState(onHandleAvailable)

    DisposableEffect(controller) {
        controller.onStartUi()
        controller.onStart()
        controller.onResume()
        currentOnHandle.value(handle)
        onDispose {
            currentOnHandle.value(null)
            controller.onPause()
            controller.onStop()
            controller.onFinish()
            controller.onDestroy()
            currentOnFinish.value()
        }
    }

    CoveTheme {
        ChannelUploadsScreen(controller)
    }
}

@Composable
private fun ChannelUploadsScreen(controller: ChannelUploadsController) {
    val density = LocalDensity.current
    val resources = LocalResources.current
    val colorScheme = MaterialTheme.colorScheme
    val firstShelfY = with(density) { resources.getDimension(R.dimen.first_shelf_y).toDp() }
    val contentLeft = with(density) { resources.getDimension(R.dimen.content_left).toDp() }
    val topBarTop = with(density) { resources.getDimension(R.dimen.topbar_top).toDp() }
    val searchFieldRequester = remember { FocusRequester() }

    LaunchedEffect(controller.searchFocusGen) {
        if (controller.searchFocusGen > 0) {
            try {
                searchFieldRequester.requestFocus()
            } catch (_: IllegalStateException) {
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = firstShelfY)
        ) {
            key(controller.grid) {
                controller.grid.Content()
            }
        }

        if (controller.searchEnabled) {
            val transition = rememberInfiniteTransition(label = "uploadsVoicePulse")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = VoiceMic.THROB_MS.toInt(), easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "uploadsVoicePhase"
            )
            val pulseScale = if (controller.listening) VoiceMic.scaleAt(phase) else 1f

            Row(
                modifier = Modifier.padding(start = contentLeft, top = topBarTop),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                CoveIconButton(
                    onClick = controller::onVoiceClicked,
                    modifier = Modifier
                        .size(36.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                controller.grid.focusContent()
                                true
                            } else {
                                false
                            }
                        },
                    shape = CircleShape,
                    containerColor = if (controller.listening) colorScheme.primary else colorScheme.surfaceContainerHigh,
                    contentColor = if (controller.listening) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                    focusedContainerColor = if (controller.listening) colorScheme.primary else colorScheme.inverseSurface,
                    focusedContentColor = if (controller.listening) colorScheme.onPrimary else colorScheme.inverseOnSurface,
                    focusedScale = 1.06f,
                    onFocusChanged = { controller.searchBarFocused = it }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = stringResource(R.string.search_by_voice),
                        modifier = Modifier.size(18.dp)
                    )
                }

                CovePillButton(
                    onClick = controller::onSearchClicked,
                    modifier = Modifier
                        .width(315.dp)
                        .height(36.dp)
                        .focusRequester(searchFieldRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                controller.grid.focusContent()
                                true
                            } else {
                                false
                            }
                        },
                    shape = CircleShape,
                    containerColor = colorScheme.surfaceContainerHigh,
                    contentColor = colorScheme.onSurfaceVariant,
                    focusedContainerColor = colorScheme.inverseSurface,
                    focusedContentColor = colorScheme.inverseOnSurface,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    onFocusChanged = { controller.searchBarFocused = it }
                ) {
                    Text(
                        text = controller.searchText,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (controller.hasKindToggle) {
                    CoveIconButton(
                        onClick = controller::onKindToggleClicked,
                        modifier = Modifier
                            .size(36.dp)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                    controller.grid.focusContent()
                                    true
                                } else {
                                    false
                                }
                            },
                        shape = CircleShape,
                        containerColor = colorScheme.surfaceContainerHigh,
                        contentColor = colorScheme.onSurfaceVariant,
                        focusedContainerColor = colorScheme.inverseSurface,
                        focusedContentColor = colorScheme.inverseOnSurface,
                        focusedScale = 1.06f,
                        onFocusChanged = { controller.kindToggleFocused = it }
                    ) {
                        Icon(
                            painter = painterResource(
                                if (controller.isShorts) R.drawable.ic_shorts else R.drawable.ic_smart_display
                            ),
                            contentDescription = stringResource(R.string.context_menu_videos),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (controller.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ExpressiveLoadingIndicator(contained = false)
            }
        }
    }
}
