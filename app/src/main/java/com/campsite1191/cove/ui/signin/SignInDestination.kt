package com.campsite1191.cove.ui.signin

import android.content.Context
import android.text.TextUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.di.SignInPresenterEntryPoint
import com.campsite1191.cove.presenter.YTSignInPresenter
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.rememberPalette
import com.campsite1191.cove.util.QrCodeEncoder
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.SignInView
import com.campsite1191.cove.view.HostActivityView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

data class SignInUiState(
    val userCode: String = "",
    val description: String = "",
    val highlight: String = "",
    val qrUrl: String = YTSignInPresenter.SIGN_IN_URL,
    val fullSignInUrl: String? = null
)

/**
 * Imperative hooks for the host (the nav host): a new start while sign-in is open asks the presenter for a new code.
 */
class SignInDestinationHandle {
    internal var restart: (() -> Unit)? = null

    fun onRestarted() {
        restart?.invoke()
    }
}

/**
 * Sign in: actions on the start side, QR code and user code on the end side, in Compose with a StateFlow
 * driven by the sign-in presenter callbacks.
 */
@Composable
fun SignInDestination(
    onClose: () -> Unit,
    handle: SignInDestinationHandle = remember { SignInDestinationHandle() }
) {
    val context = LocalContext.current
    val currentContext = rememberUpdatedState(context)
    val currentOnClose = rememberUpdatedState(onClose)
    val presenter = remember { SignInPresenterEntryPoint.from(context) }
    val mutableState = remember { MutableStateFlow(placeholderState(context)) }

    val viewImpl = remember {
        object : SignInView, HostActivityView {
            override val hostActivity: android.app.Activity? get() = Utils.findActivity(currentContext.value)

            override fun showCode(userCode: String, signInUrl: String) {
                showCode(userCode, signInUrl, signInUrl)
            }

            override fun showCode(userCode: String, signInUrl: String, fullSignInUrl: String) {
                val context = currentContext.value
                val code = if (TextUtils.isEmpty(userCode)) {
                    context.getString(CommonR.string.signin_view_error)
                } else {
                    userCode
                }
                val description = context.getString(CommonR.string.signin_view_description, signInUrl)
                mutableState.update {
                    it.copy(
                        userCode = code,
                        description = description,
                        highlight = signInUrl,
                        qrUrl = fullSignInUrl,
                        fullSignInUrl = fullSignInUrl
                    )
                }
            }

            override fun close() {
                currentOnClose.value()
            }
        }
    }

    DisposableEffect(presenter, viewImpl, handle) {
        val restartHandler: () -> Unit = {
            if (presenter.onViewRestarted()) {
                mutableState.value = placeholderState(currentContext.value)
            }
        }
        handle.restart = restartHandler
        presenter.view = viewImpl
        presenter.onViewInitialized()

        onDispose {
            if (handle.restart === restartHandler) {
                handle.restart = null
            }
            if (!presenter.isReplacedView(viewImpl)) {
                presenter.onViewDestroyed()
            }
        }
    }

    val uiState by mutableState.collectAsState()

    CoveTheme {
        SignInScreen(
            state = uiState,
            onDone = { presenter.onActionClicked() },
            onOpenBrowser = { url -> Utils.openLinkExt(currentContext.value, url) }
        )
    }
}

private fun placeholderState(context: Context): SignInUiState = SignInUiState(
    userCode = context.getString(CommonR.string.signin_view_title),
    description = context.getString(CommonR.string.signin_view_description, ""),
    highlight = "",
    qrUrl = YTSignInPresenter.SIGN_IN_URL,
    fullSignInUrl = null
)

@Composable
private fun SignInScreen(
    state: SignInUiState,
    onDone: () -> Unit,
    onOpenBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val palette = rememberPalette()
    val resources = LocalResources.current
    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }
    val redColor = Color(ContextCompat.getColor(context, CommonR.color.red))
    val doneRequester = remember { FocusRequester() }
    val qrSizePx = resources.getDimensionPixelSize(R.dimen.signin_qr_size)
    var qrBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(state.qrUrl, qrSizePx) {
        val bitmap = withContext(Dispatchers.Default) {
            QrCodeEncoder.toBitmap(state.qrUrl, qrSizePx)
        }
        if (bitmap != null && !bitmap.isRecycled) {
            qrBitmap = bitmap.asImageBitmap()
        }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        try {
            doneRequester.requestFocus()
        } catch (e: IllegalStateException) {
            // Not attached yet; the first action will take the focus when the user navigates to it.
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.mipmap.app_logo_semi_red),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = dimenDp(R.dimen.signin_left), top = dimenDp(R.dimen.player_margin))
                .size(dimenDp(R.dimen.logo_width), dimenDp(R.dimen.logo_height))
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = dimenDp(R.dimen.signin_left), top = dimenDp(R.dimen.signin_title_top))
        ) {
            Text(
                text = stringResource(CommonR.string.add_account),
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.width(dimenDp(R.dimen.signin_item_width))
            )

            Spacer(Modifier.height(dimenDp(R.dimen.signin_list_top)))

            SignInAction(
                iconRes = R.drawable.ic_smartphone,
                text = stringResource(CommonR.string.signin_view_action_text),
                radius = dimenDp(R.dimen.rail_item_radius),
                focusedPill = palette.focusedPill,
                onFocusedPill = palette.onFocusedPill,
                width = dimenDp(R.dimen.signin_item_width),
                height = dimenDp(R.dimen.signin_item_height),
                itemGap = dimenDp(R.dimen.signin_item_gap),
                iconSize = dimenDp(R.dimen.rail_icon_size),
                iconStart = dimenDp(R.dimen.signin_item_icon_start),
                textStart = dimenDp(R.dimen.signin_item_text_start),
                focusRequester = doneRequester,
                onClick = onDone
            )

            SignInAction(
                iconRes = R.drawable.ic_open_in_browser,
                text = stringResource(CommonR.string.login_from_browser),
                radius = dimenDp(R.dimen.rail_item_radius),
                focusedPill = palette.focusedPill,
                onFocusedPill = palette.onFocusedPill,
                width = dimenDp(R.dimen.signin_item_width),
                height = dimenDp(R.dimen.signin_item_height),
                itemGap = dimenDp(R.dimen.signin_item_gap),
                iconSize = dimenDp(R.dimen.rail_icon_size),
                iconStart = dimenDp(R.dimen.signin_item_icon_start),
                textStart = dimenDp(R.dimen.signin_item_text_start),
                onClick = { state.fullSignInUrl?.let(onOpenBrowser) }
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = dimenDp(R.dimen.signin_qr_left), top = dimenDp(R.dimen.signin_qr_top))
                .size(dimenDp(R.dimen.signin_qr_size))
                .clip(RoundedCornerShape(dimenDp(R.dimen.signin_qr_radius)))
                .background(Color.White)
                .padding(dimenDp(R.dimen.signin_qr_padding))
        ) {
            val bitmap = qrBitmap
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = dimenDp(R.dimen.signin_text_left), top = dimenDp(R.dimen.signin_text_top))
                .width(dimenDp(R.dimen.signin_text_width)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val description = if (state.highlight.isNotEmpty() && state.description.contains(state.highlight)) {
                val start = state.description.indexOf(state.highlight)
                val end = start + state.highlight.length
                AnnotatedString.Builder(state.description).apply {
                    addStyle(SpanStyle(color = redColor), start, end)
                }.toAnnotatedString()
            } else {
                AnnotatedString(state.description)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(dimenDp(R.dimen.signin_item_gap)))
            Text(
                text = state.userCode,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SignInAction(
    iconRes: Int,
    text: String,
    radius: Dp,
    focusedPill: Color,
    onFocusedPill: Color,
    width: Dp,
    height: Dp,
    itemGap: Dp,
    iconSize: Dp,
    iconStart: Dp,
    textStart: Dp,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }
    // As pill_text: the content color, the focused pill's while focused
    val contentColor = if (focused) onFocusedPill else LocalContentColor.current

    Box(
        modifier = Modifier
            .padding(bottom = itemGap)
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(radius))
            .background(if (focused) focusedPill else Color.Transparent)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = iconStart)
                .size(iconSize)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = textStart)
        )
    }
}
