package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SignInView

open class SignInPresenter protected constructor(context: Context?) : BasePresenter<SignInView>(context) {
    private var presenter: SignInPresenter? = null
    private var waiting = false

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        unhold()
    }

    override fun onViewInitialized() {
        if (javaClass != SignInPresenter::class.java) {
            doWait(false)
            return
        }

        val context = checkNotNull(context) { "No context" }
        val ytPresenter = YTSignInPresenter.instance(context)
        val googlePresenter = GoogleSignInPresenter.instance(context)

        presenter = if (ytPresenter.isWaiting()) {
            ytPresenter
        } else if (googlePresenter.isWaiting()) {
            googlePresenter
        } else {
            //throw new IllegalStateException("At least one nested sign in presenter should be initialized.");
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

        if (!YTSignInPresenter.instance(context).isWaiting() && !GoogleSignInPresenter.instance(context).isWaiting()) {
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

    protected fun isWaiting(): Boolean = waiting

    open fun start() {
        getViewManager().startView(SignInView::class.java)
        doWait(true)
    }

    open fun unhold() {
        instance = null
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        private var instance: SignInPresenter? = null

        @JvmStatic
        fun instance(context: Context?): SignInPresenter {
            val current = instance ?: SignInPresenter(context).also { instance = it }

            current.context = context

            return current
        }
    }
}
