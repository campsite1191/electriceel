package com.campsite1191.cove.ui.browse

import android.os.Bundle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.campsite1191.cove.di.AccountSettingsPresenterEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.HideContentDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.di.OldVideosDataEntryPoint
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
import com.campsite1191.cove.di.QuickTogglePresenterEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.di.SplashEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.di.YTSignInEntryPoint
import com.campsite1191.cove.ui.navigation.DestinationHandle
import com.campsite1191.cove.util.Utils

class BrowseHandle internal constructor(private val controller: BrowseController) : DestinationHandle {
    override fun onKeyDown(keyCode: Int): Boolean = controller.onKeyDown(keyCode)
    override fun onBackPressed(): Boolean = controller.onBackPressed()
}

@Composable
fun BrowseDestination(onHandleAvailable: (BrowseHandle?) -> Unit = {}) {
    val context = LocalContext.current
    val hostContext = remember(context) { Utils.findActivity(context) ?: context }
    val controller = remember(hostContext) {
        BrowseController(hostContext).apply {
            mainUIData = MainUIDataEntryPoint.from(hostContext)
            generalData = GeneralDataEntryPoint.from(hostContext)
            searchPresenter = SearchEntryPoint.from(hostContext)
            splashPresenter = SplashEntryPoint.from(hostContext)
            mediaServiceManager = MediaServiceEntryPoint.from(hostContext)
            presenter = BrowseEntryPoint.from(hostContext)
            ytSignInPresenter = YTSignInEntryPoint.from(hostContext)
            quickTogglePresenter = QuickTogglePresenterEntryPoint.from(hostContext)
            accountSettingsPresenter = AccountSettingsPresenterEntryPoint.from(hostContext)
            viewManager = ViewManagerEntryPoint.from(hostContext)
            channelGroupFilterData = ChannelGroupFilterDataEntryPoint.from(hostContext)
            watchLaterData = WatchLaterDataEntryPoint.from(hostContext)
            collaborationsData = CollaborationsDataEntryPoint.from(hostContext)
            oldVideosData = OldVideosDataEntryPoint.from(hostContext)
            openedVideosData = OpenedVideosDataEntryPoint.from(hostContext)
            streamedData = StreamedDataEntryPoint.from(hostContext)
            hideContentData = HideContentDataEntryPoint.from(hostContext)
            onCreate(Bundle())
            onActivityCreated(null)
        }
    }
    val rootView = remember(controller) { requireNotNull(controller.onCreateView(null)) }
    val handle = remember(controller) { BrowseHandle(controller) }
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
            controller.onDestroyView()
            controller.onDestroy()
        }
    }

    AndroidView(factory = { rootView }, modifier = Modifier.fillMaxSize())
}
