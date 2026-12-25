@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.tv.material3.ExperimentalTvMaterial3Api::class
)

package com.campsite1191.cove.ui.browse

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button as TvButton
import androidx.tv.material3.ButtonDefaults as TvButtonDefaults
import androidx.tv.material3.Icon as TvIcon
import androidx.tv.material3.IconButton as TvIconButton
import androidx.tv.material3.IconButtonDefaults as TvIconButtonDefaults
import androidx.tv.material3.Text as TvText
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.ambientBackdropGlow
import com.campsite1191.cove.util.ImageRefresh

/** Profile picker: expressive Compose profile cards, add account tile, and guest action. */
@SuppressLint("ViewConstructor")
class AccountPickerView(context: Context) : FrameLayout(context) {
    interface Listener {
        fun onAccountSelected(account: Account?)
        fun onAccountSettings()
        fun onAddAccount()
    }

    private var listener: Listener? = null
    private var accounts by mutableStateOf<List<Account>>(emptyList())
    private var focusGeneration by mutableIntStateOf(0)

    init {
        isClickable = true
        val composeView = ComposeView(context).apply {
            setContent {
                CoveTheme {
                    AccountPickerContent(
                        accounts = accounts,
                        focusGeneration = focusGeneration,
                        onSelect = { account -> listener?.onAccountSelected(account) },
                        onSettings = { listener?.onAccountSettings() },
                        onAdd = { listener?.onAddAccount() }
                    )
                }
            }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun updateListener(listener: Listener?) {
        this.listener = listener
    }

    fun updateAccounts(accounts: List<Account>?) {
        this.accounts = accounts.orEmpty()
        focusGeneration++
    }

    companion object {
        fun inflate(parent: ViewGroup): AccountPickerView = AccountPickerView(parent.context).also {
            it.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }
}

@Composable
private fun AccountPickerContent(
    accounts: List<Account>,
    focusGeneration: Int,
    onSelect: (Account?) -> Unit,
    onSettings: () -> Unit,
    onAdd: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val selectedIndex = accounts.indexOfFirst { it.isSelected }.takeIf { it >= 0 } ?: 0
    val requesters = remember(accounts.size) { List(accounts.size + 1) { FocusRequester() } }

    LaunchedEffect(focusGeneration, accounts.size) {
        val target = requesters.getOrNull(selectedIndex) ?: requesters.lastOrNull() ?: return@LaunchedEffect
        repeat(15) {
            withFrameNanos { }
            try {
                if (target.requestFocus()) return@LaunchedEffect
            } catch (_: IllegalStateException) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .ambientBackdropGlow(colorScheme.primary)
            .padding(horizontal = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.who_is_watching),
            style = MaterialTheme.typography.displaySmallEmphasized,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(40.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)
        ) {
            itemsIndexed(accounts) { index, account ->
                AccountTile(
                    account = account,
                    requester = requesters[index],
                    onClick = { onSelect(account) },
                    onSettings = onSettings
                )
            }
            item {
                AddAccountTile(
                    requester = requesters[accounts.size],
                    onClick = onAdd
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        TvButton(
            onClick = { onSelect(null) },
            modifier = Modifier
                .defaultMinSize(minWidth = 180.dp)
                .heightIn(min = 44.dp),
            shape = TvButtonDefaults.shape(shape = CircleShape),
            colors = TvButtonDefaults.colors(
                containerColor = colorScheme.surfaceContainerHigh,
                contentColor = colorScheme.onSurface,
                focusedContainerColor = colorScheme.inverseSurface,
                focusedContentColor = colorScheme.inverseOnSurface
            ),
            scale = TvButtonDefaults.scale(focusedScale = 1.05f),
            contentPadding = PaddingValues(horizontal = 24.dp)
        ) {
            TvText(
                text = stringResource(R.string.watch_as_guest),
                style = MaterialTheme.typography.labelLargeEmphasized
            )
        }
    }
}

@Composable
private fun AccountTile(
    account: Account,
    requester: FocusRequester,
    onClick: () -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var tileFocused by remember { mutableStateOf(false) }
    var settingsFocused by remember { mutableStateOf(false) }
    val active = tileFocused || settingsFocused
    val scale by animateFloatAsState(
        targetValue = if (tileFocused) 1.08f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "accountTileScale"
    )
    val avatarShape = if (tileFocused) CircleShape else MaterialShapes.Cookie12Sided.toShape()
    val url = account.avatarImageUrl
    val version = remember(url) { ImageRefresh.getVersion(context, url) }

    Column(
        modifier = Modifier.width(136.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .focusRequester(requester)
                .onFocusChanged { tileFocused = it.isFocused }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (tileFocused) {
                            Modifier.border(2.5.dp, colorScheme.inverseSurface, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .padding(4.dp)
                    .clip(avatarShape)
                    .background(colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(url)
                        .apply {
                            if (version != 0L) {
                                memoryCacheKeyExtra(ImageRefresh.VERSION_KEY, ImageRefresh.getVersionKey(version))
                            }
                        }
                        .transformations(CircleCropTransformation())
                        .build(),
                    contentDescription = account.name ?: account.email,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.ic_account_circle),
                    error = painterResource(R.drawable.ic_account_circle),
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (account.isSelected) {
                Surface(
                    shape = CircleShape,
                    color = colorScheme.primary,
                    contentColor = colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = account.name ?: account.email ?: "",
            style = if (active) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.titleMedium,
            color = if (active) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        val handle = if (account.name != null) account.email else null
        if (!handle.isNullOrEmpty()) {
            Text(
                text = handle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(8.dp))

        AnimatedVisibility(
            visible = active,
            enter = fadeIn(motionScheme.fastEffectsSpec()),
            exit = fadeOut(motionScheme.fastEffectsSpec())
        ) {
            TvIconButton(
                onClick = onSettings,
                modifier = Modifier
                    .size(32.dp)
                    .onFocusChanged { settingsFocused = it.isFocused },
                shape = TvIconButtonDefaults.shape(shape = CircleShape),
                colors = TvIconButtonDefaults.colors(
                    containerColor = colorScheme.surfaceContainerHigh,
                    contentColor = colorScheme.onSurfaceVariant,
                    focusedContainerColor = colorScheme.inverseSurface,
                    focusedContentColor = colorScheme.inverseOnSurface
                ),
                scale = TvIconButtonDefaults.scale(focusedScale = 1.08f)
            ) {
                TvIcon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.settings_accounts),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun AddAccountTile(
    requester: FocusRequester,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "addAccountScale"
    )
    val bg by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else colorScheme.surfaceContainerHigh,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "addAccountBg"
    )
    val fg by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurface,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "addAccountFg"
    )

    Column(
        modifier = Modifier.width(136.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .focusRequester(requester)
                .onFocusChanged { focused = it.isFocused }
                .clip(if (focused) CircleShape else MaterialShapes.SoftBurst.toShape())
                .background(bg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = stringResource(CommonR.string.add_account),
                tint = fg,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = stringResource(CommonR.string.add_account),
            style = if (focused) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.titleMedium,
            color = if (focused) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
