// The JVM names of the members of the common atomic classes.
@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

import kotlin.concurrent.atomics.*

open class Counter {
    open val count: AtomicInt = AtomicInt(1)
}

fun box(): String {
    val c = Counter().count
    c.store(c.load() + 1)
    if (c.fetchAndAdd(2) != 2 || c.addAndFetch(3) != 7 || c.exchange(5) != 7 || !c.compareAndSet(5, 6)) return "int: ${c.load()}"
    c += 2
    if (c.incrementAndFetch() != 9) return "increment"
    val r = AtomicReference("a")
    r.store(r.load() + "b")
    if (r.exchange("c") != "ab") return "reference"
    val l = AtomicLongArray(2)
    l.storeAt(1, 4)
    if (l.addAndFetchAt(1, 3) != 7L || l.loadAt(1) != 7L || l.exchangeAt(1, 1) != 7L || !l.compareAndSetAt(1, 1, 2)) return "array"
    val load = c::load
    return if (load() == 9) "OK" else "reference to load"
}
