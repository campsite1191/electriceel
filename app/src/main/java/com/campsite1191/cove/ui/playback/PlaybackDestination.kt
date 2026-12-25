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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    val playbackPresenter = remember(hostContext) { PlaybackEntryPoint.from(hostContext) }
    val appDialogPresenter = remember(hostContext) { AppDialogEntryPoint.from(hostContext) }
    val playerData = remember(hostContext) { PlayerDataEntryPoint.from(hostContext) }
    val generalData = remember(hostContext) { GeneralDataEntryPoint.from(hostContext) }
    val playerTweaksData = remember(hostContext) { PlayerTweaksDataEntryPoint.from(hostContext) }
    val playerClockData = remember(hostContext) { PlayerClockDataEntryPoint.from(hostContext) }
    val videoMenuPresenter = remember(hostContext) { VideoMenuPresenterEntryPoint.from(hostContext) }
    val controller = remember(hostContext) { ComposePlaybackController(hostContext) }
    controller.playbackPresenter = playbackPresenter
    controller.appDialogPresenter = appDialogPresenter
    controller.playerDataValue = playerData
    controller.generalData = generalData
    controller.playerTweaksDataValue = playerTweaksData
    controller.playerClockData = playerClockData
    controller.videoMenuPresenter = videoMenuPresenter
    controller.finishAction = { currentOnFinish.value() }
    val createdController = remember(controller) {
        controller.onCreate(Bundle())
        controller
    }
    val rootView = remember(createdController) { createdController.onCreateView(android.view.LayoutInflater.from(hostContext), null, null) }
    val handle = remember(createdController) { PlaybackHandle(createdController) }
    val currentOnHandleAvailable = rememberUpdatedState(onHandleAvailable)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(controller, rootView, lifecycleOwner) {
        controller.onViewCreated(rootView, null)
        // Match Fragment's lifecycle: controller initialization reads the surface created with the view.
        controller.onActivityCreated(null)
        controller.onStart()
        controller.onResume()
        currentOnHandleAvailable.value(handle)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller.onStart()
                Lifecycle.Event.ON_RESUME -> controller.onResume()
                Lifecycle.Event.ON_PAUSE -> controller.onPause()
                Lifecycle.Event.ON_STOP -> controller.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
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
