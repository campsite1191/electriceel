package com.campsite1191.cove.presenter

import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.presenter.dialogs.AccountSelectionPresenter
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job

@Singleton
class YTSignInPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val youtubeSignInService: SignInService,
    private val accountSelectionPresenter: AccountSelectionPresenter
) : SignInPresenter(context) {
    private var signInAction: Job? = null

    fun unhold() {
        Coroutines.disposeActions(signInAction)
        // A singleton can't be dropped as the old instance(context) did: reset what a recreated instance used to reset.
        resetWaiting()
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
        signInAction = youtubeSignInService.signInObserve()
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
                        accountSelectionPresenter.also { it.context = context }.show(true)
                    }
                }
            )
    }

    companion object {
        private const val TAG = "YTSignInPresenter"
        const val SIGN_IN_URL = "https://yt.be/activate" // 18+, no search history
        private const val QR_SIGN_IN_URL = "https://youtube.com/qr/activate/"
        // private static final String SIGN_IN_URL = "https://youtube.com/tv/activate"; // 18+, no search history
        // private static final String SIGN_IN_URL = "https://youtube.com/activate"; // age restricted, supports search history
    }
}
