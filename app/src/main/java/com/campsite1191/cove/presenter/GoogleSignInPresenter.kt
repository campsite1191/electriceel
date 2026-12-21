package com.campsite1191.cove.presenter

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.googleapi.oauth2.impl.GoogleSignInService
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.ErrorMessages
import kotlinx.coroutines.Job
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe

class GoogleSignInPresenter private constructor(context: Context) : SignInPresenter(context) {
    private val signInService: GoogleSignInService = GoogleSignInService.instance()
    private var signInAction: Job? = null
    private var callback: Runnable? = null

    fun unhold() {
        Coroutines.disposeActions(signInAction)
        instance = null
    }

    override fun onViewDestroyed() {
        super.onViewDestroyed()
        unhold()
    }

    override fun onViewInitialized() {
        super.onViewInitialized()
        Coroutines.disposeActions(signInAction)
        updateUserCode()
    }

    override fun onActionClicked() {
        view?.close()
    }

    private fun updateUserCode() {
        signInAction = signInService.signInObserve()
            .subscribe(
                { code -> view?.showCode(code.getSignInCode() ?: "", code.getSignInUrl() ?: "") },
                { error ->
                    Log.e(TAG, String.format("Sign in error: %s", error?.message))
                    view?.showCode(ErrorMessages.describe(error) ?: "", "")
                },
                {
                    // Success
                    view?.close()

                    callback?.run()
                }
            )
    }

    /**
     * A sign-in on its own: the success callback of an earlier start (e.g. a backup left unfinished) doesn't run after it
     */
    override fun start() {
        start(null)
    }

    /**
     * The request isn't disposed here: onViewInitialized replaces it. A start while the screen is on top doesn't show it
     * again, and disposing would leave that screen without a code or with one that never signs in.
     */
    fun start(onSuccess: Runnable?) {
        callback = onSuccess
        super.start()
    }

    companion object {
        private const val TAG = "GoogleSignInPresenter"

        @SuppressLint("StaticFieldLeak")
        private var instance: GoogleSignInPresenter? = null

        @JvmStatic
        fun instance(context: Context?): GoogleSignInPresenter {
            val current = instance ?: GoogleSignInPresenter(checkNotNull(context)).also { instance = it }

            current.context = context

            return current
        }
    }
}
