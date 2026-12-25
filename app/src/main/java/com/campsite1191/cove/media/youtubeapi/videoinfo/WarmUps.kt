package com.campsite1191.cove.media.youtubeapi.videoinfo

import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

private val warmUpsLock = ReentrantLock()

/**
 * The playback warm-ups of this run (see FormatInfoWrapper#warmUp), the last [MAX_RUNS]: when each ran and how each of its steps
 * ended. The run's first video start says from them whether it ran before the video and what it had got ready, or not. Any thread.
 */
class WarmUps private constructor() {
    fun interface Clock {
        fun now(): Long
    }

    /**
     * A step of a run, e.g. the player data. Its times are [SystemClock.elapsedRealtime].
     */
    class Step constructor(
        val name: String,
        val startMs: Long,
        val endMs: Long,
        val result: String?,
        val detail: String? = null
    ) {
        val isOpen: Boolean
            get() = endMs == WarmUps.OPEN
    }

    /**
     * A warm-up as it was when looked at
     */
    class Run(val startMs: Long, val endMs: Long, steps: List<Step>) {
        /**
         * In the order they ran
         */
        val steps: List<Step> = steps.toList()

        val isOpen: Boolean
            get() = endMs == WarmUps.OPEN
    }

    internal class MutableRun(val startMs: Long) {
        var endMs: Long = WarmUps.OPEN

        val steps: MutableList<Step> = ArrayList()
    }

    /**
     * The warm-up running, till [end]
     */
    class Recorder internal constructor(private val runValue: MutableRun) {
        /**
         * A step starts, ended by the one returned
         */
        fun beginStep(name: String): StepRecorder {
            (warmUpsLock).withLock {
                runValue.steps.add(Step(name, WarmUps.clock.now(), WarmUps.OPEN, null))

                return StepRecorder(runValue, runValue.steps.size - 1)
            }
        }

        fun end() {
            (warmUpsLock).withLock {
                if (runValue.endMs == WarmUps.OPEN) {
                    runValue.endMs = WarmUps.clock.now()
                }
            }
        }
    }

    class StepRecorder internal constructor(private val runValue: MutableRun, private val index: Int) {
        /**
         * Once: a step ended again is ignored
         */
        fun end(result: String?) {
            end(result, null)
        }

        /**
         * @param detail what it ran (see Step#detail)
         */
        fun end(result: String?, detail: String?) {
            (warmUpsLock).withLock {
                val step = runValue.steps[index]

                if (step.isOpen) {
                    runValue.steps[index] = Step(step.name, step.startMs, WarmUps.clock.now(), result, detail)
                }
            }
        }
    }

    companion object {
        const val MAX_RUNS = 4

        /**
         * Of a run or a step still going
         */
        const val OPEN = -1L

        @VisibleForTesting
        var clock: Clock = Clock { SystemClock.elapsedRealtime() }

        private val runs = ArrayList<MutableRun>()

        /**
         * A warm-up starts: the oldest kept is forgotten past [MAX_RUNS]
         */
        fun begin(): Recorder {
            (warmUpsLock).withLock {
                val run = MutableRun(WarmUps.clock.now())
                runs.add(run)

                while (runs.size > WarmUps.MAX_RUNS) {
                    runs.removeAt(0)
                }

                return Recorder(run)
            }
        }

        /**
         * The warm-ups of this run kept, the oldest first, the one going on too
         */
        fun snapshot(): List<Run> {
            (warmUpsLock).withLock {
                val result = ArrayList<Run>()

                for (run in runs) {
                    result.add(Run(run.startMs, run.endMs, ArrayList(run.steps)))
                }

                return result.toList()
            }
        }

        @VisibleForTesting
        fun resetForTesting() {
            (warmUpsLock).withLock {
                runs.clear()
                WarmUps.clock = Clock { SystemClock.elapsedRealtime() }
            }
        }
    }
}
