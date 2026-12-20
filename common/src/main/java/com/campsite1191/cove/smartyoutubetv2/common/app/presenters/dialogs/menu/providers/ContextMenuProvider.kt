package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import java.lang.ref.WeakReference

abstract class ContextMenuProvider(context: Context, idx: Int) {
    private val contextRef = WeakReference(context)
    val id: Long = START_ID shl idx

    // NOTE: We can't use the ApplicationContext because providers often use EditDialog internally
    val context: Context?
        get() = contextRef.get()

    abstract fun getTitleResId(): Int
    abstract fun onClicked(item: Video, callback: VideoMenuCallback?)
    abstract fun isEnabled(item: Video?): Boolean
    abstract fun getMenuType(): Int

    companion object {
        @JvmField
        var MENU_TYPE_ANY = 0

        @JvmField
        var MENU_TYPE_VIDEO = 1

        @JvmField
        var MENU_TYPE_SECTION = 2

        private const val START_ID = 1L shl 50
    }
}
