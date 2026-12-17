package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import androidx.core.graphics.ColorUtils
import kotlin.math.hypot

/**
 * Colors laid out in a grid, sorted across and down: each beside the ones it looks most like (by DeltaE).
 */
object ColorGrid {
    private const val GREY_CHROMA = 5.0
    private const val EPSILON = 1e-9

    /**
     * The colors, given in their loop (in hue order from the red), in a grid of the columns, row by row.
     */
    @JvmStatic
    fun layout(colors: IntArray, columns: Int): IntArray {
        val count = colors.size

        if (count < 3) {
            return IntArray(count) { it }
        }

        val distance = Array(count) { DoubleArray(count) }
        val lightness = DoubleArray(count)
        val grey = BooleanArray(count)

        for (i in 0 until count) {
            val lab = lab(colors[i])
            lightness[i] = lab[0]
            grey[i] = hypot(lab[1], lab[2]) < GREY_CHROMA

            for (j in i + 1 until count) {
                distance[i][j] = DeltaE.between(colors[i], colors[j])
                distance[j][i] = distance[i][j]
            }
        }

        val loop = loop(grey, distance)
        val neighbors = neighbors(count, columns)
        val fixed = BooleanArray(count)
        fixed[0] = true
        var best: IntArray? = null
        var bestDifference = Double.MAX_VALUE

        for (start in 0 until count) {
            for (lightUp in booleanArrayOf(false, true)) {
                val layout = cut(loop, start, lightUp, columns, lightness)
                polish(layout, distance, neighbors, fixed)
                val difference = difference(layout, distance, neighbors)

                if (difference < bestDifference - EPSILON) {
                    best = layout
                    bestDifference = difference
                }
            }
        }

        var result = best ?: IntArray(count) { it }

        for (color in 1 until count) {
            if (grey[color]) {
                result = placeGrey(result, color, distance, neighbors, fixed)
            }
        }

        return result
    }

    private fun placeGrey(
        layout: IntArray,
        grey: Int,
        distance: Array<DoubleArray>,
        neighbors: Array<IntArray>,
        fixed: BooleanArray,
    ): IntArray {
        var from = 0
        while (layout[from] != grey) {
            from++
        }

        var best = layout
        var bestCell = from
        var bestLikeness = Double.MAX_VALUE
        var bestDifference = Double.MAX_VALUE

        for (cell in layout.indices) {
            if (fixed[cell] || neighbors[cell].isEmpty()) {
                continue
            }

            val placed = layout.clone()
            swap(placed, from, cell)
            fixed[cell] = true
            polish(placed, distance, neighbors, fixed)
            fixed[cell] = false
            val likeness = around(placed, cell, distance, neighbors) / neighbors[cell].size
            val difference = difference(placed, distance, neighbors)

            if (likeness < bestLikeness - EPSILON ||
                (likeness < bestLikeness + EPSILON && difference < bestDifference - EPSILON)
            ) {
                best = placed
                bestCell = cell
                bestLikeness = likeness
                bestDifference = difference
            }
        }

        fixed[bestCell] = true
        return best
    }

    private fun loop(grey: BooleanArray, distance: Array<DoubleArray>): IntArray {
        val loop = mutableListOf<Int>()

        for (i in grey.indices) {
            if (!grey[i]) {
                loop.add(i)
            }
        }

        for (i in grey.indices) {
            if (!grey[i]) {
                continue
            }

            if (loop.isEmpty()) {
                loop.add(i)
                continue
            }

            var after = 0
            for (place in 1 until loop.size) {
                if (distance[i][loop[place]] < distance[i][loop[after]]) {
                    after = place
                }
            }

            loop.add(after + 1, i)
        }

        return IntArray(loop.size) { loop[it] }
    }

    private fun cut(loop: IntArray, start: Int, lightUp: Boolean, columns: Int, lightness: DoubleArray): IntArray {
        val count = lightness.size
        val rows = (count + columns - 1) / columns
        val tall = if (count % columns == 0) columns else count % columns
        val cells = IntArray(count)
        var next = 0

        for (column in 0 until columns) {
            if (next >= count) {
                break
            }
            val height = if (column < tall) rows else rows - 1
            val shades = mutableListOf<Int>()

            for (row in 0 until height) {
                shades.add(loop[(start - next + 2 * count) % count])
                next++
            }

            shades.sortWith { a, b ->
                if (lightUp) lightness[b].compareTo(lightness[a]) else lightness[a].compareTo(lightness[b])
            }

            for (row in 0 until height) {
                cells[row * columns + column] = shades[row]
            }
        }

        for (cell in 0 until count) {
            if (cells[cell] == 0) {
                swap(cells, 0, cell)
                break
            }
        }

        return cells
    }

    @JvmStatic
    fun difference(cells: IntArray, distance: Array<DoubleArray>, neighbors: Array<IntArray>): Double {
        var sum = 0.0

        for (cell in cells.indices) {
            for (neighbor in neighbors[cell]) {
                if (neighbor > cell) {
                    sum += distance[cells[cell]][cells[neighbor]]
                }
            }
        }

        return sum
    }

    @JvmStatic
    fun neighbors(count: Int, columns: Int): Array<IntArray> {
        return Array(count) { cell ->
            val column = cell % columns
            val around = IntArray(4)
            var size = 0

            if (column > 0) {
                around[size++] = cell - 1
            }
            if (column < columns - 1 && cell + 1 < count) {
                around[size++] = cell + 1
            }
            if (cell >= columns) {
                around[size++] = cell - columns
            }
            if (cell + columns < count) {
                around[size++] = cell + columns
            }

            around.copyOf(size)
        }
    }

    private fun polish(cells: IntArray, distance: Array<DoubleArray>, neighbors: Array<IntArray>, fixed: BooleanArray) {
        var smaller: Boolean
        do {
            smaller = false

            for (a in cells.indices) {
                if (fixed[a]) {
                    continue
                }

                for (b in a + 1 until cells.size) {
                    if (!fixed[b] && swapChange(cells, a, b, distance, neighbors) < -EPSILON) {
                        swap(cells, a, b)
                        smaller = true
                    }
                }
            }
        } while (smaller)
    }

    private fun swapChange(cells: IntArray, a: Int, b: Int, distance: Array<DoubleArray>, neighbors: Array<IntArray>): Double {
        val before = around(cells, a, distance, neighbors) + around(cells, b, distance, neighbors)
        swap(cells, a, b)
        val after = around(cells, a, distance, neighbors) + around(cells, b, distance, neighbors)
        swap(cells, a, b)
        return after - before
    }

    private fun around(cells: IntArray, cell: Int, distance: Array<DoubleArray>, neighbors: Array<IntArray>): Double {
        var sum = 0.0
        for (neighbor in neighbors[cell]) {
            sum += distance[cells[cell]][cells[neighbor]]
        }
        return sum
    }

    private fun swap(cells: IntArray, a: Int, b: Int) {
        val swap = cells[a]
        cells[a] = cells[b]
        cells[b] = swap
    }

    private fun lab(color: Int): DoubleArray {
        val lab = DoubleArray(3)
        ColorUtils.RGBToLAB((color shr 16) and 0xFF, (color shr 8) and 0xFF, color and 0xFF, lab)
        return lab
    }
}
