@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.widgets.time

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.style.TextAlign
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.manager.TickleManager
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.tabularNumerals
import com.campsite1191.cove.util.helpers.DateHelper
import com.campsite1191.cove.view.PlaybackView

/**
 * Corner clocks stacked: the time over the ending time, both full white; the ending is
 * secondary by size only, using the library's TitleMedium/LabelMedium tokens (both Medium
 * weight as shipped). 24-hour only.
 */
@Composable
fun CornerClocks(clocks: CornerClocksUpdater) {
    Column(horizontalAlignment = Alignment.End) {
        if (clocks.showClock) {
            Text(
                clocks.timeText,
                style = MaterialTheme.typography.titleMedium.tabularNumerals(),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End
            )
        }
        if (clocks.showEnding) {
            clocks.endingText?.let { ending ->
                Text(
                    ending,
                    style = MaterialTheme.typography.labelMedium.tabularNumerals(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

/**
 * Browse/title clocks: the time over the date, end-aligned to one edge, in the host theme's
 * text color (white on the legacy title, the Cove primary color in the Cove top bar).
 * The date is usually wider than the time: centering the two lines would align neither edge.
 */
@Composable
fun TitleClocks(clocks: CornerClocksUpdater, textColor: Color) {
    Column(horizontalAlignment = Alignment.End) {
        if (clocks.showClock) {
            Text(
                clocks.timeText,
                style = MaterialTheme.typography.titleLargeEmphasized.tabularNumerals(),
                color = textColor,
                textAlign = TextAlign.End
            )
        }
        if (clocks.showDate) {
            Spacer(Modifier.height(dimensionResource(R.dimen.clock_date_gap)))
            Text(
                clocks.dateText,
                style = MaterialTheme.typography.labelLargeEmphasized.tabularNumerals(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End
            )
        }
    }
}

/** Sets the corner clocks content. For the Java side (PlaybackController), which owns the prefs. */
fun ComposeView.setCornerClocksContent(clocks: CornerClocksUpdater) {
    setContent { CoveTheme { CornerClocks(clocks) } }
}

/** Sets the title clocks content. For the Java side, which owns the prefs and theme color. */
fun ComposeView.setTitleClocksContent(clocks: CornerClocksUpdater, textColor: Int) {
    setContent { CoveTheme { TitleClocks(clocks, Color(textColor)) } }
}

/**
 * Corner clock state and its updater: the minute tick (see TickleManager) and player data
 * changes (the speed the ending time is corrected by), registered only while a clock is enabled.
 */
class CornerClocksUpdater(context: Context) :
    TickleManager.TickleListener,
    OnDataChange {
    var showClock by mutableStateOf(false)
    var showDate by mutableStateOf(false)
    var showEnding by mutableStateOf(false)
    var timeText by mutableStateOf("")
    var dateText by mutableStateOf("")
    var endingText by mutableStateOf<String?>(null)

    private val appContext = context.applicationContext
    private val playerData = PlayerDataEntryPoint.from(appContext)
    private var isRegistered = false

    fun updateEnabled(enabled: Boolean) {
        if (enabled == isRegistered) {
            if (enabled) {
                update()
            }
            return
        }

        isRegistered = enabled

        if (enabled) {
            TickleManager.instance.addListener(this)
            playerData.registerOnChange(this)
            update()
        } else {
            TickleManager.instance.removeListener(this)
            playerData.removeOnChange(this)
        }
    }

    override fun onTickle() = update()

    override fun onDataChange() = update()

    fun update() {
        timeText = DateHelper.currentTimeShort
        dateText = DateHelper.currentDateShort
        endingText = endingTimeText()
    }

    private fun endingTimeText(): String? {
        val playbackView: PlaybackView = PlaybackEntryPoint.from(appContext).view ?: return null
        val video = playbackView.videoProp ?: return null

        if (video.isLive) {
            return null
        }

        val correctedMs = ((playbackView.durationMsValue - playbackView.positionMsValue) / playerData.speed).toLong()

        return if (correctedMs > 0) DateHelper.toShortTime(System.currentTimeMillis() + correctedMs) else null
    }
}
