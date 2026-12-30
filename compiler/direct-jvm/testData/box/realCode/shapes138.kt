// FILE: a8.kt
package a8

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = g { t }
val w: Int = 1

// FILE: a9.kt
package a9

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = g { t }
val w: Int = 1
}

// FILE: b0.kt
package b0

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = g { w }
val w: Int = 1

// FILE: b1.kt
package b1

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = g { w }
val w: Int = 1
}

// FILE: b2.kt
package b2

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = g { w }
val w: Int = 1
}

// FILE: b3.kt
package b3

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { g { w }; t = 1; w = 1 }
}

// FILE: c2.kt
package c2

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = cg { t }
val w: Int = 1

// FILE: c3.kt
package c3

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = cg { t }
val w: Int = 1
}

// FILE: c4.kt
package c4

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = cg { w }
val w: Int = 1

// FILE: c5.kt
package c5

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = cg { w }
val w: Int = 1
}

// FILE: c6.kt
package c6

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = cg { w }
val w: Int = 1
}

// FILE: c7.kt
package c7

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { cg { w }; t = 1; w = 1 }
}

// FILE: c9.kt
package c9

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = ng { t }
val w: Int = 1

// FILE: d0.kt
package d0

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = ng { t }
val w: Int = 1
}

// FILE: d1.kt
package d1

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = ng { w }
val w: Int = 1

// FILE: d2.kt
package d2

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = ng { w }
val w: Int = 1
}

// FILE: d3.kt
package d3

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = ng { w }
val w: Int = 1
}

// FILE: d4.kt
package d4

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { ng { w }; t = 1; w = 1 }
}

// FILE: d7.kt
package d7

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = run { t }
val w: Int = 1
}

// FILE: d9.kt
package d9

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = run { w }
val w: Int = 1
}

// FILE: e0.kt
package e0

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = run { w }
val w: Int = 1
}

// FILE: e1.kt
package e1

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { run { w }; t = 1; w = 1 }
}

// FILE: e3.kt
package e3

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = { t }()
val w: Int = 1

// FILE: e4.kt
package e4

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = { t }()
val w: Int = 1
}

// FILE: e5.kt
package e5

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = { w }()
val w: Int = 1

// FILE: e6.kt
package e6

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = { w }()
val w: Int = 1
}

// FILE: e7.kt
package e7

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = { w }()
val w: Int = 1
}

// FILE: e8.kt
package e8

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { { w }(); t = 1; w = 1 }
}

// FILE: f7.kt
package f7

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = (fun(): Int { return t })()
val w: Int = 1

// FILE: f8.kt
package f8

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = (fun(): Int { return t })()
val w: Int = 1
}

// FILE: f9.kt
package f9

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = (fun(): Int { return w })()
val w: Int = 1

// FILE: g0.kt
package g0

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = (fun(): Int { return w })()
val w: Int = 1
}

// FILE: g1.kt
package g1

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = (fun(): Int { return w })()
val w: Int = 1
}

// FILE: g2.kt
package g2

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { (fun(): Int { return w })(); t = 1; w = 1 }
}

// FILE: h8.kt
package h8

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = g { l.map { t }; 1 }
val w: Int = 1

// FILE: h9.kt
package h9

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = g { l.map { t }; 1 }
val w: Int = 1
}

// FILE: i0.kt
package i0

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = g { l.map { w }; 1 }
val w: Int = 1

// FILE: i1.kt
package i1

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = g { l.map { w }; 1 }
val w: Int = 1
}

// FILE: i2.kt
package i2

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = g { l.map { w }; 1 }
val w: Int = 1
}

// FILE: i3.kt
package i3

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { g { l.map { w }; 1 }; t = 1; w = 1 }
}

// FILE: i5.kt
package i5

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = lazy { t }.value
val w: Int = 1

// FILE: i6.kt
package i6

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = lazy { t }.value
val w: Int = 1
}

// FILE: i7.kt
package i7

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
val t: Int = lazy { w }.value
val w: Int = 1

// FILE: i8.kt
package i8

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = lazy { w }.value
val w: Int = 1
}

// FILE: i9.kt
package i9

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = lazy { w }.value
val w: Int = 1
}

// FILE: j0.kt
package j0

val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int
val w: Int
init { lazy { w }.value; t = 1; w = 1 }
}

// FILE: k2.kt
package k2

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
for (x in l.mn { null }) m(x)
}

// FILE: k3.kt
package k3

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q = l.mn { null }
for (x in q) m(x)
}

// FILE: k5.kt
package k5

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q: List<String> = l.mn { null }
}

// FILE: k6.kt
package k6

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q = l.mn { null }
}

// FILE: k7.kt
package k7

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
for (x in l.mn { if (it == 1) null else null }) m(x)
}

// FILE: k8.kt
package k8

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q = l.mn { if (it == 1) null else null }
for (x in q) m(x)
}

// FILE: l0.kt
package l0

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q: List<String> = l.mn { if (it == 1) null else null }
}

// FILE: l1.kt
package l1

val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q = l.mn { if (it == 1) null else null }
}

// FILE: box.kt
fun box(): String {
    return "OK"
}
