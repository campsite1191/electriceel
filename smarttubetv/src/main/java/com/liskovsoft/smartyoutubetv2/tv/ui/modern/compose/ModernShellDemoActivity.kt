package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

/**
 * Preview of the Compose modern browse shell (navigation rail and top bar) on the `compose-modern`
 * branch. The real screens take it over once their content moves to Compose.
 */
class ModernShellDemoActivity : LeanbackActivity() {
    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ModernColorScheme.apply(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(ComposeView(this).apply { setContent { ModernShellPreview() } })
    }
}

@Composable
private fun ModernShellPreview() {
    val controller = rememberModernShellController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val state = remember {
        ModernShellState().apply {
            sections = listOf(
                ShellSection(MediaGroup.TYPE_HOME, "Home"),
                ShellSection(MediaGroup.TYPE_SHORTS, "Shorts"),
                ShellSection(MediaGroup.TYPE_SUBSCRIPTIONS, "Subscriptions"),
                ShellSection(MediaGroup.TYPE_HISTORY, "History"),
                ShellSection(MediaGroup.TYPE_USER_PLAYLISTS, "Playlists"),
                ShellSection(MediaGroup.TYPE_WATCH_LATER, "Watch later"),
                ShellSection(MediaGroup.TYPE_MUSIC, "Music"),
                ShellSection(MediaGroup.TYPE_GAMING, "Gaming"),
                ShellSection(MediaGroup.TYPE_NEWS, "News"),
                ShellSection(MediaGroup.TYPE_SPORTS, "Sports"),
                ShellSection(MediaGroup.TYPE_MOVIES, "Movies"),
                ShellSection(MediaGroup.TYPE_LIVE, "Live"),
                ShellSection(MediaGroup.TYPE_SETTINGS, "Settings"),
            )
            selectedId = MediaGroup.TYPE_HOME
            accountName = "Account"
            searchText = "Search"
            logoResId = ModernColorScheme.logo(context)
        }
    }

    ModernBrowseShell(
        controller = controller,
        state = state,
        host = remember {
            object : ModernShellHost {
                override fun onSectionFocused(sectionId: Int) {
                    state.selectedId = sectionId
                }

                override fun onSectionClicked(sectionId: Int) {
                    state.selectedId = sectionId
                }

                override fun onSectionLongPressed(sectionId: Int) = Unit
                override fun onAccountClicked() = Unit
                override fun onAccountLongClicked() = Unit
                override fun onSearchClicked() = Unit
                override fun onMicClicked() = Unit
                override fun onLanguageClicked() = Unit
                override fun onQuickToggleClicked() = Unit
                override fun onBackgroundVideoClicked() = Unit
                override fun onKindToggleClicked() = Unit
                override fun onExpandChanged(fraction: Float) = Unit
                override fun onFocusContent() {
                    controller.focusContent()
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize())
    }
}
