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
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.VideoMenuPresenterEntryPoint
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
            onActivityCreated(null)
        }
    }
    val rootView = remember(controller) { requireNotNull(controller.onCreateView(null)) }
    val handle = remember(controller) { ChannelHandle(controller) }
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
