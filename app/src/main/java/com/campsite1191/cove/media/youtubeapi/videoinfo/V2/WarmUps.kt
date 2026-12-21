package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import java.util.Collections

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
    class Step @JvmOverloads constructor(@JvmField val name: String, @JvmField val startMs: Long, @JvmField val endMs: Long,
                                        @JvmField val result: String?, @JvmField val detail: String? = null) {
        val isOpen: Boolean
            get() = endMs == WarmUps.OPEN
    }

    /**
     * A warm-up as it was when looked at
     */
    class Run(@JvmField val startMs: Long, @JvmField val endMs: Long, steps: List<Step>) {
        /**
         * In the order they ran
         */
        @JvmField
        val steps: List<Step> = Collections.unmodifiableList(steps)

        val isOpen: Boolean
            get() = endMs == WarmUps.OPEN
    }

    internal class MutableRun(@JvmField val startMs: Long) {
        @JvmField
        var endMs: Long = WarmUps.OPEN

        @JvmField
        val steps: MutableList<Step> = ArrayList()
    }

    /**
     * The warm-up running, till [end]
     */
    class Recorder internal constructor(private val mRun: MutableRun) {
        /**
         * A step starts, ended by the one returned
         */
        fun beginStep(name: String): StepRecorder {
            synchronized(WarmUps::class.java) {
                mRun.steps.add(Step(name, WarmUps.sClock.now(), WarmUps.OPEN, null))

                return StepRecorder(mRun, mRun.steps.size - 1)
            }
        }

        fun end() {
            synchronized(WarmUps::class.java) {
                if (mRun.endMs == WarmUps.OPEN) {
                    mRun.endMs = WarmUps.sClock.now()
                }
            }
        }
    }

    class StepRecorder internal constructor(private val mRun: MutableRun, private val mIndex: Int) {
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
            synchronized(WarmUps::class.java) {
                val step = mRun.steps[mIndex]

                if (step.isOpen) {
                    mRun.steps[mIndex] = Step(step.name, step.startMs, WarmUps.sClock.now(), result, detail)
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
        @JvmField
        var sClock: Clock = Clock { SystemClock.elapsedRealtime() }

        private val sRuns = ArrayList<MutableRun>()

        /**
         * A warm-up starts: the oldest kept is forgotten past [MAX_RUNS]
         */
        @JvmStatic
        fun begin(): Recorder {
            synchronized(WarmUps::class.java) {
                val run = MutableRun(WarmUps.sClock.now())
                sRuns.add(run)

                while (sRuns.size > WarmUps.MAX_RUNS) {
                    sRuns.removeAt(0)
                }

                return Recorder(run)
            }
        }

        /**
         * The warm-ups of this run kept, the oldest first, the one going on too
         */
        @JvmStatic
        fun snapshot(): List<Run> {
            synchronized(WarmUps::class.java) {
                val result = ArrayList<Run>()

                for (run in sRuns) {
                    result.add(Run(run.startMs, run.endMs, ArrayList(run.steps)))
                }

                return Collections.unmodifiableList(result)
            }
        }

        @JvmStatic
        @VisibleForTesting
        fun resetForTesting() {
            synchronized(WarmUps::class.java) {
                sRuns.clear()
                WarmUps.sClock = Clock { SystemClock.elapsedRealtime() }
            }
        }
    }
}
