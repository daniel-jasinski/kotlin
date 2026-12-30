// WITH_STDLIB
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: suss1/h.kt
package suss1
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss1/main.kt
package suss1
fun main() = go {
    var n = 0
    run({ x: String -> pause(); n += x.length; pause() }, "abc")
    run({ println(it) }, 1)
    val d = D { a -> pause(); "r$a$n" }
    println(d.go(4)); println(d.x())
}
// FILE: suss1/log.kt
package suss1
fun println(x: Any?) = log.line(x)
// FILE: suss2/h.kt
package suss2
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss2/main.kt
package suss2
fun main() = go {
    val f: suspend (Int) -> String = { pause(); "f$it" }
    println(D(f).go(2)); println(D(f) == D(f))
    println(D(::q).go(2))
}
// FILE: suss2/log.kt
package suss2
fun println(x: Any?) = log.line(x)
// FILE: suss3/h.kt
package suss3
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss3/main.kt
package suss3
fun main() = go { FF("a", "b").collect { println(it); pause(); println(it + "!") }; FF(1, 2).collect { v -> println(v + 1) }; FF<Int?>(null).collect { println(it) } }
// FILE: suss3/log.kt
package suss3
fun println(x: Any?) = log.line(x)
// FILE: suss4/h.kt
package suss4
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss4/main.kt
package suss4
fun main() = go { val r = R { l, d -> pause(); length + l.toInt() + d.toInt() }; with(r) { println("abc".ext(2L, 3.5)) } }
// FILE: suss4/log.kt
package suss4
fun println(x: Any?) = log.line(x)
// FILE: suss5/h.kt
package suss5
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss5/main.kt
package suss5
class K(val p: String) { fun c(): C<Int> = C { pause(); println(p + it) }; suspend fun all(f: F<Int>) { f.collect { v -> pause(); println("$p $v"); if (v == 2) return@collect; println("on") } } }
fun main() = go { K("k").c().emit(3); K("z").all(FF(1, 2, 3)) }
// FILE: suss5/log.kt
package suss5
fun println(x: Any?) = log.line(x)
// FILE: suss6/h.kt
package suss6
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss6/main.kt
package suss6
fun main() = go { try { FF(1, 2).collect { pause(); if (it == 2) throw IllegalStateException("x$it"); println(it) } } catch (e: IllegalStateException) { println(e.message) } }
// FILE: suss6/log.kt
package suss6
fun println(x: Any?) = log.line(x)
// FILE: suss7/h.kt
package suss7
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss7/main.kt
package suss7
fun main() = go { var s = 0L; FF(1L, 2L).collect { x -> s += x; val y = x * 2; pause(); s += y }; println(s); FF(1.5).collect(object : C<Double> { override suspend fun emit(value: Double) { println(value) } }) }
// FILE: suss7/log.kt
package suss7
fun println(x: Any?) = log.line(x)
// FILE: suss8/h.kt
package suss8
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss8/main.kt
package suss8
fun main() = go { val l = D { a -> val inner = D { b -> pause(); "$a/$b" }; inner.go(a + 1) }; println(l.go(1)) }
// FILE: suss8/log.kt
package suss8
fun println(x: Any?) = log.line(x)
// FILE: suss9/h.kt
package suss9
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss9/main.kt
package suss9
fun take(d: D) = d
fun main() = go { println(take { "z$it" }.go(1)); val g: suspend (Int) -> String = ::q; println(take(g).go(5)); println(take(::q).go(6)) }
// FILE: suss9/log.kt
package suss9
fun println(x: Any?) = log.line(x)
// FILE: suss10/h.kt
package suss10
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss10/main.kt
package suss10
fun interface U { suspend fun u() }
fun main() = go { val us = listOf(U { println("1") }, U { pause(); println("2") }); for (u in us) u.u(); FF(us[0]).collect { it.u() } }
// FILE: suss10/log.kt
package suss10
fun println(x: Any?) = log.line(x)
// FILE: suss12/h.kt
package suss12
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss12/main.kt
package suss12
fun <T, R> F<T>.map(f: suspend (T) -> R): F<R> = object : F<R> { override suspend fun collect(c: C<R>) { this@map.collect { c.emit(f(it)) } } }
fun main() = go { FF(1, 2).map { pause(); it * 2 }.collect { println(it) } }
// FILE: suss12/log.kt
package suss12
fun println(x: Any?) = log.line(x)
// FILE: suss13/h.kt
package suss13
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: suss13/main.kt
package suss13
fun <T, R> F<T>.map(f: (T) -> R): F<R> = object : F<R> { override suspend fun collect(c: C<R>) = this@map.collect { v -> c.emit(f(v)) } }
fun main() = go { FF("a").map { it + it }.collect { println(it) } }
// FILE: suss13/log.kt
package suss13
fun println(x: Any?) = log.line(x)
// FILE: susx7/h.kt
package susx7
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: susx7/main.kt
package susx7
fun t(d: D) = d
fun n(i: Int) = "n$i"
fun main() { go { println(t(::n).go(1)) } }
// FILE: susx7/log.kt
package susx7
fun println(x: Any?) = log.line(x)
// FILE: susx8/h.kt
package susx8
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*
val queue = ArrayList<() -> Unit>()
suspend fun pause(): Unit = suspendCoroutine { c -> queue.add { c.resume(Unit) } }
fun go(b: suspend () -> Unit) { b.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.getOrThrow() }); while (queue.isNotEmpty()) queue.removeAt(0)() }
fun interface C<in T> { suspend fun emit(value: T) }
fun interface D { suspend fun go(a: Int): String; fun x() = 1 }
fun interface R { suspend fun String.ext(l: Long, d: Double): Int }
interface F<out T> { suspend fun collect(c: C<T>) }
class FF<T>(vararg val ts: T) : F<T> { override suspend fun collect(c: C<T>) { for (t in ts) { pause(); c.emit(t) } } }
suspend fun <T> run(c: C<T>, t: T) = c.emit(t)
suspend fun q(a: Int): String { pause(); return "q$a" }
// FILE: susx8/main.kt
package susx8
fun main() { val f: (Int) -> String = { "n$it" }; go { println(D(f).go(1)) } }
// FILE: susx8/log.kt
package susx8
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("suss1", "1\nr43\n1\n") { suss1.main() } +
        gives("suss2", "f2\ntrue\nq2\n") { suss2.main() } +
        gives("suss3", "a\na!\nb\nb!\n2\n3\nnull\n") { suss3.main() } +
        gives("suss4", "8\n") { suss4.main() } +
        gives("suss5", "k3\nz 1\non\nz 2\nz 3\non\n") { suss5.main() } +
        gives("suss6", "1\nx2\n") { suss6.main() } +
        gives("suss7", "9\n1.5\n") { suss7.main() } +
        gives("suss8", "1/2\n") { suss8.main() } +
        gives("suss9", "z1\nq5\nq6\n") { suss9.main() } +
        gives("suss10", "1\n2\n1\n") { suss10.main() } +
        gives("suss12", "2\n4\n") { suss12.main() } +
        gives("suss13", "aa\n") { suss13.main() } +
        gives("susx7", "n1\n") { susx7.main() } +
        gives("susx8", "n1\n") { susx8.main() }
    return failed.ifEmpty { "OK" }
}
