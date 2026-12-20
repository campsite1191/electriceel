package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video

import java.util.ArrayList

/**
 * The rows of a screen that show no video (see VideoGroupObjectAdapter.showsNoVideo), kept off the screen to show again in their place
 * when the filters change (see ShownVideoFilter): every row in its order, the hidden ones too. A row shown again goes before the first
 * row shown that came after it.<br></br>
 * Rows the screen has that aren't kept here (e.g. the header of a channel) are left where they are.
 *
 * @param <R> a row of the screen
 */
class HiddenRows<R>(private val rows: Rows<R>) {
    /**
     * The rows on the screen
     */
    interface Rows<R> {
        fun size(): Int
        fun get(index: Int): R
        fun add(index: Int, row: R)
        fun remove(index: Int)
    }

    // Every row in its order, the hidden ones too
    private val all = ArrayList<R>()
    private val hidden = ArrayList<R>()

    /**
     * The row was added to the screen: in its order, before the row shown after it
     */
    fun onShown(row: R) {
        val index = indexOf(rows, row)

        if (index == -1 || contains(all, row)) {
            return
        }

        insertBefore(findKept(index + 1), row)
    }

    /**
     * A row that shows no video yet: kept in the order it would have at the index of the screen
     */
    fun addHidden(row: R, index: Int) {
        if (contains(all, row)) {
            return
        }

        insertBefore(findKept(index), row)
        hidden.add(row)
    }

    /**
     * Takes the row off the screen, keeping its place
     */
    fun hide(row: R) {
        val index = indexOf(rows, row)

        if (index == -1 || contains(hidden, row)) {
            return
        }

        rows.remove(index)
        hidden.add(row)

        // A row the screen added before it was kept here
        if (!contains(all, row)) {
            insertBefore(findKept(index), row)
        }
    }

    /**
     * Puts the row back on the screen, before the first row shown that came after it
     */
    fun show(row: R) {
        val hiddenIndex = indexOf(hidden, row)

        if (hiddenIndex == -1) {
            return
        }

        hidden.removeAt(hiddenIndex)

        var index = rows.size()
        val order = indexOf(all, row)

        for (i in order + 1 until all.size) {
            val shownIndex = indexOf(rows, all[i])

            if (shownIndex != -1) {
                index = shownIndex
                break
            }
        }

        rows.add(index, row)
    }

    fun isHidden(row: R): Boolean {
        return contains(hidden, row)
    }

    /**
     * The row is gone for good (e.g. removed from the screen)
     */
    fun remove(row: R) {
        var index = indexOf(all, row)

        if (index != -1) {
            all.removeAt(index)
        }

        index = indexOf(hidden, row)

        if (index != -1) {
            hidden.removeAt(index)
        }
    }

    fun clear() {
        all.clear()
        hidden.clear()
    }

    /**
     * The first row kept here that's on the screen from the index on, or null
     */
    private fun findKept(from: Int): R? {
        for (i in Math.max(from, 0) until rows.size()) {
            val row = rows.get(i)

            if (contains(all, row)) {
                return row
            }
        }

        return null
    }

    private fun insertBefore(next: R?, row: R) {
        val index = if (next != null) indexOf(all, next) else -1

        all.add(if (index != -1) index else all.size, row)
    }
}

private fun <R> contains(rows: List<R>, row: R): Boolean {
    return indexOf(rows, row) != -1
}

/**
 * By reference: rows of the same title are different rows
 */
private fun <R> indexOf(rows: List<R>, row: R?): Int {
    for (i in rows.indices) {
        if (rows[i] === row) {
            return i
        }
    }

    return -1
}

private fun <R> indexOf(rows: HiddenRows.Rows<R>, row: R?): Int {
    for (i in 0 until rows.size()) {
        if (rows.get(i) === row) {
            return i
        }
    }

    return -1
}
