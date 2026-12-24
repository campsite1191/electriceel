package com.campsite1191.cove.presenter

import android.content.Context
import com.campsite1191.cove.di.GoogleSignInEntryPoint
import com.campsite1191.cove.di.YTSignInEntryPoint
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.view.SignInView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
open class SignInPresenter @Inject constructor(
    @ApplicationContext context: Context
) : BasePresenter<SignInView>(context) {
    private var presenter: SignInPresenter? = null
    private var waiting = false
    var openHandler: (() -> Boolean)? = null

    override fun onViewInitialized() {
        if (javaClass != SignInPresenter::class.java) {
            doWait(false)
            return
        }

        val context = checkNotNull(context) { "No context" }
        // The entry points: the base can't inject its own subclasses (see YTSignInEntryPoint, GoogleSignInEntryPoint).
        val ytPresenter = YTSignInEntryPoint.from(context)
        val googlePresenter = GoogleSignInEntryPoint.from(context)

        presenter = if (ytPresenter.isWaiting()) {
            ytPresenter
        } else if (googlePresenter.isWaiting()) {
            googlePresenter
        } else {
            // throw new IllegalStateException("At least one nested sign in presenter should be initialized.");
            ytPresenter
        }

        val current = presenter ?: return
        current.view = view
        current.onViewInitialized()
    }

    /**
     * The screen is singleInstance: a start while it's open shows it again without creating it (onNewIntent)
     * @return true when a sign-in waits and asks for a new code; false keeps the code shown (e.g. the app brought back from the launcher)
     */
    fun onViewRestarted(): Boolean {
        val context = checkNotNull(context) { "No context" }

        if (!YTSignInEntryPoint.from(context).isWaiting() && !GoogleSignInEntryPoint.from(context).isWaiting()) {
            return false
        }

        onViewInitialized()

        return true
    }

    open fun onActionClicked() {
        presenter?.onActionClicked()
    }

    private fun doWait(doWait: Boolean) {
        waiting = doWait
    }

    protected fun resetWaiting() {
        doWait(false)
    }

    protected fun isWaiting(): Boolean = waiting

    open fun start() {
        doWait(true)
        if (openHandler?.invoke() != true) {
            getViewManager().startView(SignInView::class.java)
        }
    }
}
