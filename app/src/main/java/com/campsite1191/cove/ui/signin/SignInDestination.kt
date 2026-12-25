@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.signin

import android.content.Context
import android.text.TextUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.di.SignInPresenterEntryPoint
import com.campsite1191.cove.presenter.YTSignInPresenter
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.tabularNumerals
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
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme
    val resources = LocalResources.current
    fun dimenDp(id: Int): Dp = with(density) { resources.getDimension(id).toDp() }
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
                width = dimenDp(R.dimen.signin_item_width),
                height = dimenDp(R.dimen.signin_item_height),
                itemGap = dimenDp(R.dimen.signin_item_gap),
                iconSize = dimenDp(R.dimen.rail_icon_size),
                iconStart = dimenDp(R.dimen.signin_item_icon_start),
                textStart = dimenDp(R.dimen.signin_item_text_start),
                onClick = { state.fullSignInUrl?.let(onOpenBrowser) }
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = dimenDp(R.dimen.signin_qr_left) - 20.dp, top = dimenDp(R.dimen.signin_qr_top) - 20.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(dimenDp(R.dimen.signin_qr_size))
                        .clip(MaterialTheme.shapes.largeIncreased)
                        .background(colorScheme.inverseSurface)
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

                Spacer(Modifier.height(16.dp))

                val description = if (state.highlight.isNotEmpty() && state.description.contains(state.highlight)) {
                    val start = state.description.indexOf(state.highlight)
                    val end = start + state.highlight.length
                    AnnotatedString.Builder(state.description).apply {
                        addStyle(SpanStyle(color = colorScheme.primary), start, end)
                    }.toAnnotatedString()
                } else {
                    AnnotatedString(state.description)
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(dimenDp(R.dimen.signin_text_width))
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = CircleShape,
                    color = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = state.userCode,
                        style = MaterialTheme.typography.headlineMediumEmphasized.tabularNumerals().copy(letterSpacing = 2.sp),
                        color = colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SignInAction(
    iconRes: Int,
    text: String,
    width: Dp,
    height: Dp,
    itemGap: Dp,
    iconSize: Dp,
    iconStart: Dp,
    textStart: Dp,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var focused by remember { mutableStateOf(false) }
    val container by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else colorScheme.surfaceContainerHigh,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "signInActionBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurface,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "signInActionFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "signInActionScale"
    )

    Box(
        modifier = Modifier
            .padding(bottom = itemGap)
            .width(width)
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(container)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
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
