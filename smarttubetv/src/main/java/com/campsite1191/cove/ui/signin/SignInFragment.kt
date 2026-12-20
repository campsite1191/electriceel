package com.campsite1191.cove.ui.signin

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.TextUtils
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.leanback.app.GuidedStepSupportFragment
import androidx.leanback.widget.GuidanceStylist
import androidx.leanback.widget.GuidedAction
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SignInPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.YTSignInPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SignInView
import com.campsite1191.cove.smartyoutubetv2.common.utils.QrCodeEncoder
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

class SignInFragment : GuidedStepSupportFragment(), SignInView {
    private lateinit var signInPresenter: SignInPresenter
    private var fullSignInUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        signInPresenter = SignInPresenter.instance(context)
        signInPresenter.setView(this)
    }

    override fun onActivityCreated(@Nullable savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        signInPresenter.onViewInitialized()
    }

    override fun onDestroy() {
        super.onDestroy()
        // The activity of another skin may have taken its place already (see Skins)
        if (!signInPresenter.isReplacedView(this)) {
            signInPresenter.onViewDestroyed()
        }
    }

    override fun showCode(userCode: String?, signInUrl: String?) {
        setTitle(userCode, signInUrl, null)
    }

    override fun showCode(userCode: String?, signInUrl: String?, fullSignInUrl: String?) {
        setTitle(userCode, signInUrl, fullSignInUrl)
    }

    /**
     * Brought back by a new start (see SignInActivity#onNewIntent). The code shown stays unless a sign-in waits for a new one.
     */
    fun onRestarted() {
        if (signInPresenter.onViewRestarted() && guidanceStylist.titleView != null) {
            showPlaceholder()
        }
    }

    private fun showPlaceholder() {
        fullSignInUrl = null
        guidanceStylist.titleView.setText(com.campsite1191.cove.smartyoutubetv2.common.R.string.signin_view_title)
        guidanceStylist.descriptionView.text = getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.signin_view_description, "")

        val qrCode = createQrCode(YTSignInPresenter.SIGN_IN_URL)

        if (qrCode != null) {
            guidanceStylist.iconView.setImageDrawable(qrCode)
        }
    }

    private fun setTitle(userCode: String?, signInUrl: String?, fullSignInUrl: String?) {
        val context = context ?: return

        // No code and no error message: not left on "User Code is loading…" as if still loading
        val code = if (TextUtils.isEmpty(userCode)) getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.signin_view_error) else userCode!!

        guidanceStylist.titleView.text = code

        val url = signInUrl ?: "" // e.g. Google's response without the address

        this.fullSignInUrl = fullSignInUrl ?: url

        // An error has no address: the code of the sign-in page stays
        val qrCode = createQrCode(this.fullSignInUrl!!)

        if (qrCode != null) {
            guidanceStylist.iconView.setImageDrawable(qrCode)
        }

        val description = getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.signin_view_description, url)
        val start = description.indexOf(url)
        val end = start + url.length
        val coloredDescription = Utils.color(
            description,
            ContextCompat.getColor(context, com.campsite1191.cove.smartyoutubetv2.common.R.color.red), start, end
        )

        guidanceStylist.descriptionView.text = coloredDescription
    }

    override fun close() {
        activity?.finish()
    }

    @NonNull
    override fun onCreateGuidance(@NonNull savedInstanceState: Bundle?): GuidanceStylist.Guidance {
        val title = getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.signin_view_title)
        val description = getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.signin_view_description, "")
        // The sign-in page until the code arrives
        return GuidanceStylist.Guidance(title, description, "", createQrCode(YTSignInPresenter.SIGN_IN_URL))
    }

    /**
     * Made on the device: there at once, offline too. The same size before and after the code arrives, so it doesn't move.
     */
    @Nullable
    private fun createQrCode(@Nullable url: String?): Drawable? {
        val qrCode: Bitmap = QrCodeEncoder.toBitmap(url, resources.getDimensionPixelSize(R.dimen.sign_in_qr_code_size)) ?: return null

        return BitmapDrawable(resources, qrCode)
    }

    override fun onCreateActions(@NonNull actions: MutableList<GuidedAction>, savedInstanceState: Bundle?) {
        val login = GuidedAction.Builder()
            .id(CONTINUE)
            .title(getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.signin_view_action_text))
            .build()
        val openBrowser = GuidedAction.Builder()
            .id(OPEN_BROWSER)
            .title(getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.login_from_browser))
            .build()
        actions.add(login)
        actions.add(openBrowser)
    }

    override fun onGuidedActionClicked(action: GuidedAction?) {
        if (action?.id == CONTINUE) {
            signInPresenter.onActionClicked()
        } else if (action?.id == OPEN_BROWSER) {
            fullSignInUrl?.let { Utils.openLinkExt(context, it) }
        }
    }

    private companion object {
        private const val CONTINUE = 2L
        private const val OPEN_BROWSER = 3L
    }
}
