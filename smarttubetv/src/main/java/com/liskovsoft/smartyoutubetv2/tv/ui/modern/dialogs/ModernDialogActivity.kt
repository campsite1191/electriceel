package com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs

import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.AppDialogActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernEdgeFade

/**
 * Dialogs of the modern interface: rendered as full pages when asked for, otherwise as the side panel.
 */
class ModernDialogActivity : AppDialogActivity() {
    private data class PageRequest(val path: CharSequence?)

    private var page: ModernDialogPageView? = null
    private var isRecreatedPage = false
    private var recreatedPath: CharSequence? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        isRecreatedPage = savedInstanceState != null && savedInstanceState.getBoolean(KEY_PAGE)
        recreatedPath = savedInstanceState?.getCharSequence(KEY_PAGE_PATH)
        super.onCreate(savedInstanceState)

        val decor = window.decorView
        val length = resources.getDimensionPixelSize(R.dimen.modern_panel_fading_edge)
        decor.viewTreeObserver.addOnGlobalLayoutListener {
            ModernEdgeFade.attachAll(decor, length)
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern_Preferences)
        ModernColorScheme.applyPreferences(this)
    }

    override fun onCreateDialogView(): AppDialogView {
        var request: PageRequest? = if (isRecreatedPage) PageRequest(recreatedPath) else consumePageRequest()
        val presenter = AppDialogPresenter.instance(this)

        if (request == null && presenter.isPageEnabled()) {
            request = PageRequest(presenter.titlePath)
        }

        if (request == null) {
            return super.onCreateDialogView()
        }

        overridePendingTransition(android.R.anim.fade_in, 0)
        val dialogPage = ModernDialogPageView(this, request.path)
        page = dialogPage
        setContentView(dialogPage)

        presenter.setView(dialogPage)
        val state = if (isRecreatedPage) recreatedState else null
        recreatedState = null

        if (state != null) {
            dialogPage.restoreState(state)
        } else {
            presenter.onViewInitialized()
        }

        return dialogPage
    }

    override fun onThemePickedHere() {
        val dialogPage = page ?: return

        window.decorView.post {
            if (isFinishing || isDestroyed || page == null) {
                return@post
            }

            recreatedState = dialogPage.saveState()
            recreate()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        page?.let {
            outState.putBoolean(KEY_PAGE, true)
            outState.putCharSequence(KEY_PAGE_PATH, it.requestedPath)
        }
    }

    override fun handleNavigation(event: KeyEvent?): Boolean {
        val dialogPage = page ?: return super.handleNavigation(event)
        return event != null && event.keyCode == KeyEvent.KEYCODE_BACK && dialogPage.onBackKey(event)
    }

    override fun onResume() {
        super.onResume()
        page?.setPaused(false)
    }

    override fun onPause() {
        super.onPause()
        page?.setPaused(true)
    }

    override fun onDestroy() {
        super.onDestroy()
        val dialogPage = page
        if (dialogPage != null && !isChangingConfigurations) {
            val presenter = AppDialogPresenter.instance(this)
            if (presenter.view === dialogPage) {
                presenter.onViewDestroyed()
            }
        }
    }

    override fun finish() {
        super.finish()
        if (page != null) {
            overridePendingTransition(0, android.R.anim.fade_out)
        }
    }

    companion object {
        private const val PAGE_REQUEST_TTL_MS = 3_000L
        private var pageRequestedAt = 0L
        private var requestedPath: CharSequence? = null
        private var recreatedState: ModernDialogPageView.State? = null
        private const val KEY_PAGE = "modern_dialog_page"
        private const val KEY_PAGE_PATH = "modern_dialog_page_path"

        @JvmStatic
        fun requestPage() {
            requestPage(null)
        }

        @JvmStatic
        fun requestPage(path: CharSequence?) {
            pageRequestedAt = SystemClock.uptimeMillis()
            requestedPath = path
        }

        private fun consumePageRequest(): PageRequest? {
            val requested = pageRequestedAt != 0L &&
                SystemClock.uptimeMillis() - pageRequestedAt < PAGE_REQUEST_TTL_MS
            val request = if (requested) PageRequest(requestedPath) else null
            pageRequestedAt = 0
            requestedPath = null
            return request
        }
    }
}
