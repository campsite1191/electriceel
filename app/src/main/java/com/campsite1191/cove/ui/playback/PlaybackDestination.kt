package com.campsite1191.cove.ui.playback

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.PlayerClockDataEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.VideoMenuPresenterEntryPoint
import com.campsite1191.cove.ui.navigation.DestinationHandle
import com.campsite1191.cove.util.Utils

/** Imperative key/touch hooks of the playback destination. */
class PlaybackHandle internal constructor(
    private val controller: ComposePlaybackController
) : DestinationHandle {
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (controller.dispatchCardKey(event)) return true
        if (controller.dispatchShortsKey(event)) return true
        if (controller.dispatchNavigationKey(event)) return true
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        controller.onDispatchTouchEvent(event)
        return false
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        controller.onDispatchGenericMotionEvent(event)
        return false
    }
}

/**
 * The playback screen as a Compose destination: hosts the player's root view (built in code) and
 * drives the playback controller's lifecycle from composition.
 */
@Composable
fun PlaybackDestination(
    onFinish: () -> Unit,
    onHandleAvailable: (PlaybackHandle?) -> Unit = {}
) {
    val context = LocalContext.current
    val hostContext = remember(context) { Utils.findActivity(context) ?: context }
    val currentOnFinish = rememberUpdatedState(onFinish)
    val controller = remember(hostContext) {
        ComposePlaybackController(hostContext).apply {
            playbackPresenter = PlaybackEntryPoint.from(hostContext)
            appDialogPresenter = AppDialogEntryPoint.from(hostContext)
            playerDataValue = PlayerDataEntryPoint.from(hostContext)
            generalData = GeneralDataEntryPoint.from(hostContext)
            playerTweaksDataValue = PlayerTweaksDataEntryPoint.from(hostContext)
            playerClockData = PlayerClockDataEntryPoint.from(hostContext)
            videoMenuPresenter = VideoMenuPresenterEntryPoint.from(hostContext)
            finishAction = { currentOnFinish.value() }
            onCreate(Bundle())
            onActivityCreated(null)
        }
    }
    val rootView = remember(controller) { controller.onCreateView(android.view.LayoutInflater.from(hostContext), null, null) }
    val handle = remember(controller) { PlaybackHandle(controller) }
    val currentOnHandleAvailable = rememberUpdatedState(onHandleAvailable)

    DisposableEffect(controller, rootView) {
        controller.onViewCreated(rootView, null)
        controller.onStart()
        controller.onResume()
        currentOnHandleAvailable.value(handle)
        onDispose {
            currentOnHandleAvailable.value(null)
            controller.onPause()
            controller.onStop()
            controller.onDestroyView()
            controller.onDestroy()
        }
    }

    AndroidView(
        factory = { rootView },
        modifier = Modifier.fillMaxSize()
    )
}
