// FILE: a1.kt
package a1

fun t(x: Int?) = java.util.concurrent.atomic.AtomicReference<Int>(1).compareAndSet(x, 1)

// FILE: a2.kt
package a2

fun t() = System.identityHashCode(1)

// FILE: a3.kt
package a3

fun t() = java.lang.ref.WeakReference(1)

// FILE: a4.kt
package a4

fun t() = java.util.IdentityHashMap<Int, String>()

// FILE: a5.kt
package a5

fun t() = java.util.WeakHashMap<Long, String>()

// FILE: a6.kt
package a6

fun t(s: java.util.concurrent.atomic.AtomicStampedReference<Int>) = s.compareAndSet(1, 2, 3, 4)

// FILE: a7.kt
package a7

fun t(o: java.util.Optional<String>) = synchronized(o) { 1 }

// FILE: a8.kt
package a8

fun t(o: java.time.LocalDate) { synchronized(o) { } }

// FILE: b1.kt
package b1

fun <T : Int> t(o: T) { synchronized(o) { } }

// FILE: b4.kt
package b4

fun t(o: Int?) { synchronized(o ?: "") { } }

// FILE: c5.kt
package c5

private fun p() = 1
private inline fun t(): Any = ::p
fun box(): String { t(); return "OK" }

// FILE: c6.kt
package c6

private fun p() = 1
internal inline fun t(): Int = p()
fun box() = if (t() == 1) "OK" else "no"

// FILE: c9.kt
package c9

class C { companion object { val x = 1 }; object O { val x = 1 } }
fun box() = if ((C).x + (C.O).x == 2) "OK" else "no"

// FILE: d1.kt
package d1

fun t() = (kotlin.collections.List::class)

// FILE: d2.kt
package d2

class C { class D }
fun t() = (C).D()

// FILE: d3.kt
package d3

enum class E { A }
fun box() = if ((E).valueOf("A") == (E).A) "OK" else "no"

// FILE: d4.kt
package d4

class C { var x = 1; var c: C? = null }
fun t(c: C?) { c?.c?.x = 2; (c?.c)?.x = 3 }
fun box(): String { val c = C(); c.c = C(); t(c); return if (c.c!!.x == 3) "OK" else "no" }

// FILE: d6.kt
package d6

class C { var x = arrayOf(1) }
fun t(c: C?) { (c?.x!!)[0] = 2 }

// FILE: d8.kt
package d8

class C { var x = 1 }
fun t(c: C) { (c.x)++; (c.x) += 1; ++(c.x) }
fun box(): String { val c = C(); t(c); return if (c.x == 4) "OK" else "no" }

// FILE: d9.kt
package d9

class C { var x = 1 }
fun t(c: C) { (l@ c.x) = 1 }

// FILE: box.kt
fun box(): String {
    c5.box().let { if (it != "OK") return "c5: $it" }
    c6.box().let { if (it != "OK") return "c6: $it" }
    c9.box().let { if (it != "OK") return "c9: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    d4.box().let { if (it != "OK") return "d4: $it" }
    d8.box().let { if (it != "OK") return "d8: $it" }
    return "OK"
}
