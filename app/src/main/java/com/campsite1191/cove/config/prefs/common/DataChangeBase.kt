package com.campsite1191.cove.config.prefs.common

import com.campsite1191.cove.sharedutils.misc.WeakHashSet

abstract class DataChangeBase {
    fun interface OnDataChange {
        fun onDataChange()
    }

    private val onChangeList = WeakHashSet<OnDataChange>()

    fun setOnChange(callback: OnDataChange) {
        onChangeList.add(callback)
    }

    fun removeOnChange(callback: OnDataChange) {
        onChangeList.remove(callback)
    }

    fun onDataChange() {
        onChangeList.forEach { it.onDataChange() }
    }
}
