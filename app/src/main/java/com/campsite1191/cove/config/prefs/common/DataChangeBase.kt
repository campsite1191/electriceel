package com.campsite1191.cove.config.prefs.common

import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

abstract class DataChangeBase {
    fun interface OnDataChange {
        fun onDataChange()
    }

    private val onChangeList: MutableSet<OnDataChange> = Collections.newSetFromMap(WeakHashMap())
    private val onChangeListLock = ReentrantLock()

    fun registerOnChange(callback: OnDataChange) {
        (onChangeListLock).withLock { onChangeList.add(callback) }
    }

    fun removeOnChange(callback: OnDataChange) {
        (onChangeListLock).withLock { onChangeList.remove(callback) }
    }

    fun onDataChange() {
        val callbacks = (onChangeListLock).withLock { onChangeList.toList() }
        callbacks.forEach { it.onDataChange() }
    }
}
