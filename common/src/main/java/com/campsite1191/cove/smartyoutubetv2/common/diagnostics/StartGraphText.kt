package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import java.util.Arrays
import java.util.Locale

/**
 * A start (see VideoStart) as a text waterfall, for the log: a row per stage, on a time axis from the user's action
 * <pre>
 * Video start 3420 ms dQw4w9WgXcQ: intent, first of run, TV sabr
 *                     0s        1s        2s        3s
 * player screen       |##                                   |   52
 * formats             | ##################                  | 1840
 *   lock wait         |  ###                                |  210 warm-up
 * </pre>
 */
object StartGraphText {
    internal const val BAR_WIDTH = 50
    private const val MAX_LABEL = 24

    /**
     * Between the seconds marked on the axis, at least
     */
    private const val MIN_TICK_COLUMNS = 8

    private val TICK_STEPS_MS = longArrayOf(500, 1_000, 2_000, 5_000, 10_000, 20_000, 30_000, 60_000)

    @JvmStatic
    fun render(start: VideoStart): String {
        val spanMs = getSpanMs(start)
        val labelWidth = getLabelWidth(start)
        val result = StringBuilder()

        result.append(String.format(Locale.US, if (start.isPlayed()) "Video start %d ms %s: %s" else "Video start not playing after %d ms %s: %s",
                start.totalMs, start.videoId, start.describe()))
        result.append('\n').append(axis(labelWidth, spanMs))

        for (stage in start.stages) {
            result.append('\n').append(row(stage, labelWidth, spanMs))
        }

        return result.toString()
    }

    /**
     * The time the axis spans: the start's, or longer when a stage ends after it played (it can't, but in case)
     */
    @JvmStatic
    internal fun getSpanMs(start: VideoStart): Long {
        var spanMs = Math.max(1L, start.totalMs)

        for (stage in start.stages) {
            spanMs = Math.max(spanMs, stage.endMs)
        }

        return spanMs
    }

    /**
     * Between the ticks of the axis: the shortest step that leaves room for its labels
     */
    @JvmStatic
    fun getTickStepMs(spanMs: Long, columns: Int, minTickColumns: Int): Long {
        for (step in TICK_STEPS_MS) {
            if (step * columns / Math.max(1L, spanMs) >= minTickColumns) {
                return step
            }
        }

        return TICK_STEPS_MS[TICK_STEPS_MS.size - 1]
    }

    /**
     * E.g. 1s, 1.5s
     */
    @JvmStatic
    fun formatTick(ms: Long): String {
        return if (ms % 1_000L == 0L) "${ms / 1_000}s" else String.format(Locale.US, "%.1fs", ms / 1_000f)
    }

    private fun axis(labelWidth: Int, spanMs: Long): String {
        val line = CharArray(labelWidth + 1 + BAR_WIDTH + 1)
        Arrays.fill(line, ' ')
        val step = getTickStepMs(spanMs, BAR_WIDTH, MIN_TICK_COLUMNS)

        var ms = 0L
        while (ms <= spanMs) {
            val tick = formatTick(ms)
            val column = labelWidth + 1 + toColumn(ms, spanMs)

            if (column + tick.length > line.size) {
                break
            }

            tick.toCharArray(line, column, 0, tick.length)
            ms += step
        }

        return String(line).replace(Regex("\\s+$"), "")
    }

    private fun row(stage: VideoStart.Stage, labelWidth: Int, spanMs: Long): String {
        val label = StringBuilder()

        for (i in 0 until stage.depth) {
            label.append("  ")
        }

        label.append(stage.name)
        val labelText = if (label.length > labelWidth) label.substring(0, labelWidth) else label.toString()
        val bar = CharArray(BAR_WIDTH)
        Arrays.fill(bar, ' ')
        // A stage that starts at the end is drawn in the last column
        val from = Math.min(BAR_WIDTH - 1, toColumn(stage.startMs, spanMs))
        val isMark = stage.getCategory() == VideoStart.Category.MARK

        if (isMark) {
            bar[from] = '^'
        } else {
            val to = Math.max(from + 1, Math.min(BAR_WIDTH.toLong(), (stage.endMs * BAR_WIDTH + spanMs - 1) / spanMs).toInt())

            for (i in from until to) {
                bar[i] = '#'
            }
        }

        val value = if (isMark) stage.startMs else stage.getDurationMs()
        val text = String.format(Locale.US, "%-" + labelWidth + "s|%s|%5d", labelText, String(bar), value)
        val detail = stage.detail

        return if (detail != null) text + " " + detail else text
    }

    private fun toColumn(ms: Long, spanMs: Long): Int {
        return Math.max(0L, Math.min(BAR_WIDTH.toLong(), ms * BAR_WIDTH / spanMs)).toInt()
    }

    private fun getLabelWidth(start: VideoStart): Int {
        var width = 0

        for (stage in start.stages) {
            width = Math.max(width, stage.depth * 2 + stage.name.length)
        }

        return Math.min(MAX_LABEL, width + 1)
    }
}
