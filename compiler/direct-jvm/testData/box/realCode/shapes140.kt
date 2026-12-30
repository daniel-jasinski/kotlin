// FILE: a5.kt
package a5

var Any.p: Long
 get() = 1L
 set(v) {}
fun f() { 1.p += 1 }
fun box() = "OK"

// FILE: c1.kt
package c1

fun box(): String { return "OK"; val bar = { val x = 1 }; bar() }

// FILE: c2.kt
package c2

fun box(): String { return "OK"; val bar = { 1 }; bar() }

// FILE: c3.kt
package c3

fun l(f: () -> Unit) { f() }
fun box(): String { return "OK"; l { println() } }

// FILE: c4.kt
package c4

fun box(): String { return "OK"; val bar = object { fun f() { println() }
fun g(): Int = 1 }; bar.f() }

// FILE: c5.kt
package c5

fun box(): String { return "OK"; val bar = fun(): Int { return 1 }; bar() }

// FILE: c6.kt
package c6

fun box(): String { return "OK"; val bar = fun() { }; bar() }

// FILE: c9.kt
package c9

fun box(): String { return "OK"; val bar = { if (1 > 0) println() }; bar() }

// FILE: d1.kt
package d1

fun box(): String { return "OK"; val bar = { x: Int -> }; bar(1) }

// FILE: d2.kt
package d2

fun box(): String { while (true) { return "OK"; val bar = { val x = 1 }; bar() } }

// FILE: d3.kt
package d3

fun box(): String { for (i in 0..1) { continue; val bar = { val x = 1 }; bar() }; return "OK" }

// FILE: d4.kt
package d4

fun box(): String { return "OK"; fun bar() { val x = 1 }; bar() }

// FILE: d5.kt
package d5

fun box(): String { return "OK"; val bar = { for (i in 0..1) println() }; bar() }

// FILE: d6.kt
package d6

fun box(): String { return "OK"; val bar = Runnable { println() }; bar.run() }

// FILE: d7.kt
package d7

fun box(): String { return "OK"; val bar by lazy { println() }; bar }

// FILE: d8.kt
package d8

fun box(): String { return "OK"; class L { init { println() }
val z = { val x = 1 } }; L() }

// FILE: d9.kt
package d9

fun box(): String { return "OK"; val bar: suspend () -> Unit = { val x = 1 } }

// FILE: e1.kt
package e1

fun box(): String { return "OK"; val bar = fun(x: Int) { if (x > 0) println() else println(1) }; bar(1) }

// FILE: e2.kt
package e2

fun box(): String { return "OK"; fun bar(x: Int): Int { if (x > 0) return 1; for (i in 0..x) println(); return 2 }; bar(1) }

// FILE: e3.kt
package e3

fun box(): String { return "OK"; val z = object { fun bar(x: Int): Int { if (x > 0) return 1; for (i in 0..x) println(); return 2 } }; z.bar(1) }

// FILE: e4.kt
package e4

fun box(): String { var k = 1; return "OK"; val z = { k++; while (k < 5) k++ }; z() }

// FILE: e5.kt
package e5

inline fun q(crossinline f: () -> Unit) { val z = { f() }; z() }
fun box(): String { return "OK"; q { if (1 > 0) println() } }

// FILE: box.kt
fun box(): String {
    a5.box().let { if (it != "OK") return "a5: $it" }
    c1.box().let { if (it != "OK") return "c1: $it" }
    c2.box().let { if (it != "OK") return "c2: $it" }
    c3.box().let { if (it != "OK") return "c3: $it" }
    c4.box().let { if (it != "OK") return "c4: $it" }
    c5.box().let { if (it != "OK") return "c5: $it" }
    c6.box().let { if (it != "OK") return "c6: $it" }
    c9.box().let { if (it != "OK") return "c9: $it" }
    d1.box().let { if (it != "OK") return "d1: $it" }
    d2.box().let { if (it != "OK") return "d2: $it" }
    d3.box().let { if (it != "OK") return "d3: $it" }
    d4.box().let { if (it != "OK") return "d4: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    d6.box().let { if (it != "OK") return "d6: $it" }
    d7.box().let { if (it != "OK") return "d7: $it" }
    d8.box().let { if (it != "OK") return "d8: $it" }
    d9.box().let { if (it != "OK") return "d9: $it" }
    e1.box().let { if (it != "OK") return "e1: $it" }
    e2.box().let { if (it != "OK") return "e2: $it" }
    e3.box().let { if (it != "OK") return "e3: $it" }
    e4.box().let { if (it != "OK") return "e4: $it" }
    e5.box().let { if (it != "OK") return "e5: $it" }
    return "OK"
}
