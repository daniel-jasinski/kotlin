package org.jetbrains.kotlin.direct

import java.util.concurrent.atomic.AtomicInteger

/** Deep enough for any code that a person writes. Only what a thread uses of its stack takes memory. */
private const val STACK = 256L shl 20

/**
 * Threads that share the work on the files of a module.
 *
 * What comes out does not depend on their number or their timing: the results
 * have the order of the items, and of several failures the one of the first
 * item counts.
 */
internal class Crew(private val size: Int) {
    private class Job<T, R>(val item: T) {
        @Volatile
        var result: Result<R>? = null
    }

    /** Runs [work] on every item, those of the greatest [weight] first. */
    fun <T, R> map(items: List<T>, weight: (T) -> Int, work: (T) -> R): List<R> {
        val jobs = items.map { Job<T, R>(it) }
        val order = jobs.indices.sortedByDescending { weight(items[it]) }
        val next = AtomicInteger()
        val failed = AtomicInteger(items.size)
        fun share() {
            while (true) {
                val i = order.getOrNull(next.getAndIncrement()) ?: break
                if (i > failed.get()) continue
                val result = runCatching { work(jobs[i].item) }
                jobs[i].result = result
                if (result.isFailure) failed.accumulateAndGet(i) { a, b -> minOf(a, b) }
            }
        }
        val others = List(maxOf(minOf(size, items.size) - 1, 0)) { Thread(null, { share() }, "direct-jvm-$it", STACK) }
        for (t in others) { t.isDaemon = true; t.start() }
        share()
        others.forEach { it.join() }
        return jobs.map { it.result!!.getOrThrow() }
    }

    companion object {
        /** Runs [work] on a thread with a deep stack, whatever the stack of the caller. */
        fun <R> alone(work: () -> R): R {
            val job = Job<Unit, R>(Unit)
            val thread = Thread(null, { job.result = runCatching(work) }, "direct-jvm", STACK)
            thread.isDaemon = true
            thread.start()
            thread.join()
            return job.result!!.getOrThrow()
        }
    }
}
