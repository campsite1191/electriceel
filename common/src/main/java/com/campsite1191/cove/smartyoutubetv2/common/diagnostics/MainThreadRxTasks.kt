package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.Looper

import androidx.annotation.VisibleForTesting

import java.lang.reflect.Field

import io.reactivex.plugins.RxJavaPlugins

/**
 * The Rx task the main thread ran last, for a hold of it (see MainThreadHolds): the looper names only Rx's own runnable,
 * "io.reactivex.android.schedulers.HandlerScheduler$ScheduledRunnable". SVSS1QSG #1-#2: holds of 2.1-2.4 s with a heap at 250 of 256 MB,
 * and nothing told which task ran. Told by what the task delivers to: the subscriber's own class, e.g. a presenter's lambda.
 */
object MainThreadRxTasks {
    /**
     * The looper's name of Rx's runnable on the main thread
     */
    const val SCHEDULED_RUNNABLE = "HandlerScheduler\$ScheduledRunnable"

    /**
     * The fields Rx's tasks and observers hold what they run or deliver to in, in the order looked at
     */
    private val INNER_FIELDS = arrayOf("decoratedRun", "run", "task", "downstream", "actual", "observer", "parent")

    /**
     * The fields of Rx's lambda observers, whose classes are the subscriber's
     */
    private val CALLBACK_FIELDS = arrayOf("onNext", "onSuccess", "onComplete", "onError")
    private const val MAX_DEPTH = 8

    @Volatile
    private var sMainThread: Thread? = null

    /**
     * The task the main thread ran last, null for none since it was taken
     */
    @Volatile
    private var sLast: Any? = null

    /**
     * Every Rx task is wrapped: one that runs on the main thread is kept, till the next
     */
    @JvmStatic
    fun install() {
        sMainThread = Looper.getMainLooper().thread
        RxJavaPlugins.setScheduleHandler { task -> Tagged(task) }
    }

    /**
     * The task the main thread ran last: the subscriber's class, else the task's own. Null for none. Taken once.
     */
    @JvmStatic
    fun takeLast(): String? {
        val last = sLast
        sLast = null

        return if (last != null) describe(last) else null
    }

    /**
     * The task the main thread ran last isn't asked for (a short hold's)
     */
    @JvmStatic
    fun clearLast() {
        sLast = null
    }

    @VisibleForTesting
    internal fun describe(task: Any): String {
        var current: Any? = task
        var depth = 0

        while (depth < MAX_DEPTH && current != null) {
            val name = current.javaClass.name

            if (!name.startsWith("io.reactivex.")) {
                return name
            }

            val callback = findField(current, CALLBACK_FIELDS)

            if (callback != null && !callback.javaClass.name.startsWith("io.reactivex.")) {
                return callback.javaClass.name
            }

            current = findField(current, INNER_FIELDS)
            depth++
        }

        return task.javaClass.name
    }

    private fun findField(obj: Any, names: Array<String>): Any? {
        var type: Class<*>? = obj.javaClass

        while (type != null && type != Any::class.java) {
            for (name in names) {
                try {
                    val field: Field = type.getDeclaredField(name)
                    field.isAccessible = true
                    val value = field.get(obj)

                    if (value != null && value !== obj) {
                        return value
                    }
                } catch (e: NoSuchFieldException) {
                    // Not this one's
                } catch (e: IllegalAccessException) {
                    // Not this one's
                } catch (e: RuntimeException) {
                    // Not this one's
                }
            }

            type = type.superclass
        }

        return null
    }

    private class Tagged(private val mTask: Runnable) : Runnable {
        override fun run() {
            if (Thread.currentThread() === MainThreadRxTasks.sMainThread) {
                MainThreadRxTasks.sLast = mTask
            }

            mTask.run()
        }
    }
}
