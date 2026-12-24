package com.campsite1191.cove.config.prefs.common

import java.util.Collections
import java.util.WeakHashMap

abstract class DataChangeBase {
    fun interface OnDataChange {
        fun onDataChange()
    }

    private val onChangeList: MutableSet<OnDataChange> = Collections.newSetFromMap(WeakHashMap())

    fun registerOnChange(callback: OnDataChange) {
        synchronized(onChangeList) { onChangeList.add(callback) }
    }

    fun removeOnChange(callback: OnDataChange) {
        synchronized(onChangeList) { onChangeList.remove(callback) }
    }

    fun onDataChange() {
        val callbacks = synchronized(onChangeList) { onChangeList.toList() }
        callbacks.forEach { it.onDataChange() }
    }
}
