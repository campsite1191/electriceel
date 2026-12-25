package com.campsite1191.cove.ui.channel

import android.os.Bundle
import android.view.KeyEvent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.ui.navigation.DestinationHandle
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
            onActivityCreated(null)
        }
    }
    val rootView = remember(controller) { requireNotNull(controller.onCreateView(null)) }
    val handle = remember(controller) { ChannelUploadsHandle(controller) }
    val currentOnHandle = rememberUpdatedState(onHandleAvailable)

    DisposableEffect(controller, rootView) {
        controller.onViewCreated(rootView, null)
        controller.onStart()
        controller.onResume()
        currentOnHandle.value(handle)
        onDispose {
            currentOnHandle.value(null)
            controller.onPause()
            controller.onStop()
            controller.onFinish()
            controller.onDestroyView()
            controller.onDestroy()
            currentOnFinish.value()
        }
    }

    AndroidView(factory = { rootView }, modifier = Modifier.fillMaxSize())
}
