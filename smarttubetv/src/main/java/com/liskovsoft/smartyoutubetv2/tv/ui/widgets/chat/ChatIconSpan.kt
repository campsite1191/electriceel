package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat

import androidx.annotation.DrawableRes

/**
 * An icon inside a chat or comment text (e.g. the thumb after a like count): the Compose list
 * draws the vector (see ChatMessageList), so no emoji is left in the line.
 */
class ChatIconSpan(@DrawableRes val iconRes: Int)
