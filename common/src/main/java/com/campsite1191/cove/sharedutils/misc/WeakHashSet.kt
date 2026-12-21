package com.campsite1191.cove.sharedutils.misc

import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.concurrent.CopyOnWriteArrayList

open class WeakHashSet<T> {
    private val mWeakReferences: MutableList<WeakReference<T>> = CopyOnWriteArrayList() // ConcurrentModificationException fix
    private var mIsBlocked = false
    private var mIsStopped = false

    fun interface OnItem<T> {
        fun onItem(item: T)
    }

    open fun add(item: T?): Boolean {
        if (item != null && !contains(item)) {
            cleanup()
            mWeakReferences.add(WeakReference<T>(item))
            return true
        }

        return false
    }

    open fun add(idx: Int, item: T?): Boolean {
        if (item != null && !contains(item)) {
            cleanup()
            mWeakReferences.add(idx, WeakReference<T>(item))
            return true
        }

        return false
    }

    open fun remove(item: T?) {
        if (item != null) {
            val target = item
            Helpers.removeIf(mWeakReferences) { next -> target.equals(next.get()) }
        }
    }

    open fun size(): Int {
        return mWeakReferences.size
    }

    open fun forEach(onItem: OnItem<T>) {
        if (mIsBlocked)
            return

        mIsBlocked = true
        mIsStopped = false
        try {
            for (reference in mWeakReferences) {
                if (mIsStopped)
                    break

                // Read once: a GC between two reads clears it, and the second one is null
                val item = reference.get()

                if (item != null) {
                    onItem.onItem(item)
                }
            }
        } finally {
            mIsBlocked = false
        }
    }

    open fun contains(item: T?): Boolean {
        return Helpers.containsIf(mWeakReferences) { next -> item!!.equals(next.get()) }
    }

    open fun clear() {
        mWeakReferences.clear()
    }

    open fun isEmpty(): Boolean {
        return mWeakReferences.isEmpty()
    }

    private fun cleanup() {
        Helpers.removeIf(mWeakReferences) { item -> item.get() == null }
    }

    @JvmSuppressWildcards
    open fun asList(): List<T> {
        val result: MutableList<T> = ArrayList()

        for (reference in mWeakReferences) {
            // Read once, as in forEach
            val item = reference.get()

            if (item != null) {
                result.add(item)
            }
        }

        return result
    }

    open fun stopForEach() {
        mIsStopped = true
    }
}
