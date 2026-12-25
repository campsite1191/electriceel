@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.browse

import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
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
import com.campsite1191.cove.ui.components.BrowseShell
import com.campsite1191.cove.ui.components.CoveFilterChip
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.ExpressiveLoadingIndicator
import com.campsite1191.cove.ui.navigation.DestinationHandle
import com.campsite1191.cove.ui.widgets.time.TitleClocks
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
        }
    }
    val handle = remember(controller) { BrowseHandle(controller) }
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
            controller.onDestroy()
        }
    }

    CoveTheme {
        BrowseScreen(controller)
    }
}

@Composable
private fun BrowseScreen(controller: BrowseController) {
    val density = LocalDensity.current
    val resources = LocalResources.current
    val colorScheme = MaterialTheme.colorScheme
    val contentLeft = with(density) { resources.getDimension(R.dimen.content_left).toDp() }
    val gridEndMargin = with(density) { resources.getDimension(R.dimen.grid_end_margin).toDp() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        BrowseShell(
            controller = controller.shellController,
            state = controller.shellState,
            host = controller,
            clock = { TitleClocks(controller.clockUpdater, colorScheme.onSurface) },
            // Hold the initial focus in the content until the section's first card takes it, not in the rail
            requestContentFocus = true,
            handleContentEdgeKeys = false,
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onFocusChanged { controller.contentHasFocus = it.hasFocus }
                ) {
                    val error = controller.errorState
                    if (error != null) {
                        error.Content()
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (controller.showFeedFilterBar) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = contentLeft, end = gridEndMargin, top = 4.dp, bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FeedFilter.entries.forEachIndexed { index, filter ->
                                        CoveFilterChip(
                                            label = filter.label,
                                            selected = controller.activeFeedFilter == filter,
                                            onClick = { controller.selectFeedFilter(filter) },
                                            modifier = Modifier.focusRequester(controller.filterChipRequesters[index]),
                                            onFocusChanged = { focused ->
                                                if (focused) {
                                                    controller.filterBarFocused = true
                                                    controller.focusedFilterChipIndex = index
                                                } else if (controller.focusedFilterChipIndex == index) {
                                                    controller.filterBarFocused = false
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .onFocusChanged { controller.sectionHasFocus = it.hasFocus }
                            ) {
                                val sec = controller.currentSection
                                if (sec != null) {
                                    key(sec) {
                                        sec.Content()
                                    }
                                }
                            }
                        }
                    }

                    if (controller.showGlobalLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = contentLeft, end = gridEndMargin),
                            contentAlignment = Alignment.Center
                        ) {
                            ExpressiveLoadingIndicator(contained = false)
                        }
                    }
                }
            }
        )

        val accounts = controller.accountPickerAccounts
        if (accounts != null) {
            AccountPickerOverlay(
                accounts = accounts,
                focusGeneration = controller.accountPickerFocusGen,
                onSelect = controller::onAccountSelected,
                onSettings = controller::onAccountSettings,
                onAdd = controller::onAddAccount
            )
        }
    }
}
