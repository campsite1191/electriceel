@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.channel

import android.os.Bundle
import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import com.campsite1191.cove.R
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.VideoMenuPresenterEntryPoint
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.ExpressiveLoadingIndicator
import com.campsite1191.cove.ui.navigation.DestinationHandle
import com.campsite1191.cove.util.Utils

class ChannelHandle internal constructor(private val controller: ChannelController) : DestinationHandle {
    override fun onKeyDown(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_DPAD_UP && controller.onUpKey()
}

@Composable
fun ChannelDestination(
    channelId: String?,
    onFinish: () -> Unit,
    onHandleAvailable: (ChannelHandle?) -> Unit = {}
) {
    val context = LocalContext.current
    val hostContext = remember(context) { Utils.findActivity(context) ?: context }
    val currentOnFinish = rememberUpdatedState(onFinish)
    val controller = remember(hostContext, channelId) {
        ChannelController(hostContext).apply {
            mainUIData = MainUIDataEntryPoint.from(hostContext)
            presenter = ChannelEntryPoint.from(hostContext).also { it.updateChannelId(channelId) }
            videoMenuPresenter = VideoMenuPresenterEntryPoint.from(hostContext)
            onCreate(Bundle())
        }
    }
    val handle = remember(controller) { ChannelHandle(controller) }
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
        ChannelScreen(controller)
    }
}

@Composable
private fun ChannelScreen(controller: ChannelController) {
    val density = LocalDensity.current
    val resources = LocalResources.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val rowsTopPx = resources.getDimension(R.dimen.channel_rows_top)
    val focusedTopPx = resources.getDimension(R.dimen.channel_rows_focused_top)
    val rowsTopDp = with(density) { rowsTopPx.toDp() }
    val rowsHeightDp = with(density) { resources.getDimension(R.dimen.channel_rows_height).toDp() }

    val pageTranslationY by animateFloatAsState(
        targetValue = if (controller.uiInRows) focusedTopPx - rowsTopPx else 0f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "channelPageShift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        ChannelBackdrop(
            artUrl = controller.uiArtUrl,
            inRows = controller.uiInRows,
            pageVisible = controller.uiPageVisible,
            onArtFinished = controller::onArtFinished
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (controller.uiPageVisible) 1f else 0f
                    translationY = pageTranslationY
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = rowsTopDp)
                    .height(rowsHeightDp)
                    .onFocusChanged { controller.onRowsFocusChanged(it.hasFocus) }
            ) {
                controller.rows.Content()
            }

            ChannelChromeOverlay(
                name = controller.uiName,
                info = controller.uiInfo,
                avatarUrl = controller.uiAvatarUrl,
                subscribed = controller.uiSubscribed,
                searchVisible = controller.uiSearchVisible,
                listening = controller.uiListening,
                searchText = controller.uiSearchText,
                inRows = controller.uiInRows,
                pageVisible = controller.uiPageVisible,
                actionFocusGen = controller.uiActionFocusGen,
                onAvatarFinished = controller::onAvatarFinished,
                onPlay = controller::onPlayClicked,
                onToggleSubscribe = controller::onToggleSubscribeClicked,
                onLongSubscribe = controller::onLongSubscribeClicked,
                onSort = controller::onSortClicked,
                onSearchClick = controller::onSearchClicked,
                onVoiceClick = controller::onVoiceClicked,
                onDownToRows = controller::onDownToRows
            )
        }

        if (controller.uiLoading || !controller.uiPageVisible) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ExpressiveLoadingIndicator(contained = false)
            }
        }
    }
}
