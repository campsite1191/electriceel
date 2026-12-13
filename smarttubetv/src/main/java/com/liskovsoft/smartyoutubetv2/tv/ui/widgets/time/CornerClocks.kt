package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.liskovsoft.sharedutils.helpers.DateHelper
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.misc.TickleManager
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * Corner clocks stacked: the time over the ending time ("› 15:47"), both full white; the
 * ending is secondary by size only, using the library's TitleMedium/LabelMedium tokens
 * (both Medium weight as shipped).
 */
@Composable
fun CornerClocks(clocks: CornerClocksUpdater) {
    MaterialTheme {
        Column(horizontalAlignment = Alignment.End) {
            if (clocks.showClock) {
                Text(clocks.timeText, style = MaterialTheme.typography.titleMedium,
                    color = Color.White, textAlign = TextAlign.End)
            }
            if (clocks.showEnding) {
                clocks.endingText?.let { ending ->
                    Text("\u203A $ending", style = MaterialTheme.typography.labelMedium,
                        color = Color.White, textAlign = TextAlign.End)
                }
            }
        }
    }
}

/**
 * Browse/title clocks: the time over the date, end-aligned to one edge, in the host theme's
 * text color (white on the classic title, the modern primary color in the modern top bar).
 * The date is usually wider than the time: centering the two lines would align neither edge.
 */
@Composable
fun TitleClocks(clocks: CornerClocksUpdater, textColor: Color) {
    MaterialTheme {
        Column(horizontalAlignment = Alignment.End) {
            if (clocks.showClock) {
                Text(clocks.timeText, style = MaterialTheme.typography.titleLarge
                    .copy(fontWeight = FontWeight.Medium),
                    color = textColor, textAlign = TextAlign.End)
            }
            if (clocks.showDate) {
                Spacer(Modifier.height(dimensionResource(R.dimen.modern_clock_date_gap)))
                Text(clocks.dateText, style = MaterialTheme.typography.labelLarge
                    .copy(fontWeight = FontWeight.Bold),
                    color = textColor, textAlign = TextAlign.End)
            }
        }
    }
}

/** Sets the corner clocks content. For the Java side (PlaybackFragment), which owns the prefs. */
fun ComposeView.setCornerClocksContent(clocks: CornerClocksUpdater) {
    setContent { CornerClocks(clocks) }
}

/** Sets the title clocks content. For the Java side, which owns the prefs and theme color. */
fun ComposeView.setTitleClocksContent(clocks: CornerClocksUpdater, textColor: Int) {
    setContent { TitleClocks(clocks, Color(textColor)) }
}

/**
 * Corner clock state and its updater: the minute tick (see TickleManager) and player data
 * changes (the speed the ending time is corrected by), registered only while a clock is enabled.
 */
class CornerClocksUpdater(context: Context) : TickleManager.TickleListener, OnDataChange {
    var showClock by mutableStateOf(false)
    var showDate by mutableStateOf(false)
    var showEnding by mutableStateOf(false)
    var timeText by mutableStateOf("")
    var dateText by mutableStateOf("")
    var endingText by mutableStateOf<String?>(null)

    private val appContext = context.applicationContext
    private val playerData = PlayerData.instance(appContext)
    private var isRegistered = false

    fun setEnabled(enabled: Boolean) {
        if (enabled == isRegistered) {
            if (enabled) {
                update()
            }
            return
        }

        isRegistered = enabled

        if (enabled) {
            TickleManager.instance().addListener(this)
            playerData.setOnChange(this)
            update()
        } else {
            TickleManager.instance().removeListener(this)
            playerData.removeOnChange(this)
        }
    }

    override fun onTickle() = update()

    override fun onDataChange() = update()

    fun update() {
        timeText = DateHelper.getCurrentTimeShort()
        dateText = DateHelper.getCurrentDateShort()
        endingText = endingTimeText()
    }

    private fun endingTimeText(): String? {
        val playbackView: PlaybackView = PlaybackPresenter.instance(appContext).view ?: return null
        val video = playbackView.video ?: return null

        if (video.isLive) {
            return null
        }

        val correctedMs = ((playbackView.durationMs - playbackView.positionMs) / playerData.speed).toLong()

        return if (correctedMs > 0) DateHelper.toShortTime(System.currentTimeMillis() + correctedMs) else null
    }
}
