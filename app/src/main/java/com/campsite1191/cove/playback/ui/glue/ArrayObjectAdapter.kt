package com.campsite1191.cove.playback.ui.glue

/**
 * A list of the controls row's actions. The row's actions are drawn in Compose, so the
 * adapter holds their order and state for key dispatch and updates.
 */
class ArrayObjectAdapter {
    private val items = ArrayList<Any>()

    fun size(): Int = items.size

    fun get(index: Int): Any? = items[index]

    fun indexOf(item: Any): Int = items.indexOf(item)

    fun add(item: Any) {
        add(items.size, item)
    }

    fun add(index: Int, item: Any) {
        items.add(index, item)
    }

    fun addAll(index: Int, newItems: Collection<*>) {
        var position = index
        for (item in newItems) {
            if (item != null) {
                items.add(position++, item)
            }
        }
    }

    fun remove(item: Any): Boolean = items.remove(item)

    fun replace(position: Int, item: Any) {
        items[position] = item
    }

    fun removeItems(position: Int, count: Int): Int {
        val itemsToRemove = minOf(count, items.size - position)
        if (itemsToRemove <= 0) {
            return 0
        }
        repeat(itemsToRemove) {
            items.removeAt(position)
        }
        return itemsToRemove
    }

    fun clear() {
        items.clear()
    }

    fun notifyArrayItemRangeChanged(positionStart: Int, itemCount: Int) {
        // No view binds this adapter any more: the actions are drawn in Compose.
    }
}
