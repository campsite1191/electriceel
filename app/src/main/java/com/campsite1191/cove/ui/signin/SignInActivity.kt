package com.campsite1191.cove.ui.signin

import android.content.Intent
import android.os.Bundle
import androidx.leanback.app.GuidedStepSupportFragment
import com.campsite1191.cove.ui.common.LeanbackActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SignInActivity : LeanbackActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (null == savedInstanceState) {
            GuidedStepSupportFragment.addAsRoot(this, SignInFragment(), android.R.id.content)
        }
    }

    override fun isRecreatedOnThemeOrLocaleChange(): Boolean {
        // The new account (another profile) may come just before the sign-in completes. Recreating would dispose the sign-in
        // (YTSignInPresenter.onViewDestroyed), so the screen wouldn't close and would show a new code.
        return false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        // singleInstance: a start while the screen is open brings it back without creating it again
        val fragment = GuidedStepSupportFragment.getCurrentGuidedStepSupportFragment(supportFragmentManager)

        if (fragment is SignInFragment) {
            fragment.onRestarted()
        }
    }

    override fun finish() {
        // Not super.finish(): LeanbackActivity.finish() runs finishReally() as well. Run twice, it takes two views off the
        // ViewManager stack and starts two parents (settings, then browse), so the settings cards stop opening until a restart.
        finishReally()
    }
}
