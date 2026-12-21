package com.campsite1191.cove.presenter

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.ServiceManager
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.presenter.dialogs.AccountSelectionPresenter
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.Job
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe

class YTSignInPresenter private constructor(context: Context) : SignInPresenter(context) {
    private val service: ServiceManager = YouTubeServiceManager.instance()
    private var signInAction: Job? = null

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
        signInAction = service.getSignInService().signInObserve()
            .subscribe(
                { userCode ->
                    view?.showCode(
                        userCode,
                        SIGN_IN_URL,
                        QR_SIGN_IN_URL + userCode.replace(" ", "-")
                    )
                },
                { error ->
                    Log.e(TAG, String.format("Sign in error: %s", error?.message))
                    view?.showCode(ErrorMessages.describe(error) ?: "", "")
                },
                {
                    // Success
                    view?.close()

                    val context = context
                    if (context != null) {
                        AccountSelectionPresenter.instance(context).show(true)
                    }
                }
            )
    }

    companion object {
        private const val TAG = "YTSignInPresenter"
        const val SIGN_IN_URL = "https://yt.be/activate" // 18+, no search history
        private const val QR_SIGN_IN_URL = "https://youtube.com/qr/activate/"
        //private static final String SIGN_IN_URL = "https://youtube.com/tv/activate"; // 18+, no search history
        //private static final String SIGN_IN_URL = "https://youtube.com/activate"; // age restricted, supports search history

        @SuppressLint("StaticFieldLeak")
        private var instance: YTSignInPresenter? = null

        @JvmStatic
        fun instance(context: Context?): YTSignInPresenter {
            val current = instance ?: YTSignInPresenter(checkNotNull(context)).also { instance = it }

            current.context = context

            return current
        }
    }
}
