// WITH_STDLIB
// MODULE: lib
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: lib.kt
package lib
inline fun <reified T : Any> sub(crossinline f: (T) -> Unit): (Any?) -> Unit = object : (Any?) -> Unit { override fun invoke(x: Any?) { val t = x as? T; if (t != null) f(t); log.line(x is T); log.line(x is T?); log.line(T::class.java); log.line(arrayOfNulls<T>(2).javaClass); log.line(T::class.javaObjectType) } }
inline fun <reified T> hard(): (Any?) -> T = object : (Any?) -> T { override fun invoke(x: Any?): T { log.line(x is T); return x as T } }
inline fun <reified T> soft(): (Any?) -> T? = object : (Any?) -> T? { override fun invoke(x: Any?): T? = x as? T? }
interface Conv<A> { fun name(): String; fun conv(a: Any?): A? }
inline fun <reified A> conv(noinline g: ((A) -> String)? = null) = object : Conv<A> { override fun name() = A::class.simpleName + (g == null); override fun conv(a: Any?): A? = listOf(a).filterIsInstance<A>().firstOrNull().also { x -> val r = Runnable { log.line(x is A) }; r.run() } }
inline fun <reified A> deep(crossinline g: () -> A) = object : Conv<A> { val inner = object : Conv<A> { override fun name() = A::class.java.name; override fun conv(a: Any?) = a as? A }; override fun name() = inner.name(); override fun conv(a: Any?): A? = inner.conv(a) ?: g() }
class Res(val n: String) { fun close() { log.line("close $n") } }
inline fun <R> twice(r: Res, f: (Int) -> R): R { try { f(1); return f(2) } catch (e: IllegalStateException) { log.line("caught ${e.message}"); throw e } finally { r.close() } }
inline fun <R> nested(r: Res, q: Res, onEnd: () -> Unit, f: () -> R): R { try { try { return f() } finally { q.close(); if (q.n == "x") log.line("x") else for (i in 0..1) log.line(i) } } catch (e: RuntimeException) { log.line("in " + e.message); throw e } finally { r.close(); onEnd() } }
inline fun <R> catching(f: () -> R): R? = try { f() } catch (e: Exception) { log.line("lib caught $e"); null }
inline fun <R> badEnd(f: () -> R): R { try { return f() } finally { log.line("end"); try { error("q") } catch (e: Exception) { log.line("inner") } } }
inline fun <R> thrice(f: () -> R): R { while (true) { try { return f() } finally { log.line("loop") } } }
// MODULE: main(lib)
// FILE: rlr1/main.kt
package rlr1
import lib.*
fun main() { sub<String> { println("got $it") }("a"); sub<Int> { println("got $it") }("a"); sub<Int> { println("got ${it + 1}") }(3); sub<List<*>> { println("got $it") }(listOf(1)); sub<MutableList<*>> { println("got $it") }(java.util.Collections.emptyList<Int>()); sub<String> { }(null); sub<() -> Unit> { it() }({ println("f") }); sub<(Int) -> Unit> { it(1) }({ println("f") }); sub<IntArray> { }(intArrayOf()); sub<Array<String>> { }(arrayOf("a")); sub<Unit> { }(Unit); sub<UInt> { println(it) }(3u) }
fun t(f: () -> Any?) { println(try { f() } catch (e: Throwable) { e.javaClass.simpleName + " " + e.message }) }
// FILE: rlr1/log.kt
package rlr1
fun println(x: Any?) = log.line(x)
// FILE: rlr3/main.kt
package rlr3
import lib.*
class My(val a: Int) { override fun toString() = "My$a" }
fun main() { t { conv<My>().name() }; t { conv<My>().conv(My(1)) }; t { conv<My>().conv(2) }; t { conv<Int> { "" + it }.conv(2) }; t { deep { My(2) }.name() }; t { deep { My(2) }.conv(1) }; t { deep { "q" }.conv(My(3)) }; t { deep<Any?> { null }.conv(My(3)) } ; val c = conv<List<String>>(); println(c.javaClass.genericInterfaces.toList()) }
fun t(f: () -> Any?) { println(try { f() } catch (e: Throwable) { e.javaClass.simpleName + " " + e.message }) }
// FILE: rlr3/log.kt
package rlr3
fun println(x: Any?) = log.line(x)
// FILE: rlr5/main.kt
package rlr5
import lib.*
inline fun <reified Z> w() = conv<List<Z>>()
inline fun <reified Z> w3() = conv<Array<Z>>()
fun main() { t { w<String>().name() }; t { w3<String>().conv(arrayOf("a"))!!.size } }
fun t(f: () -> Any?) { println(try { f() } catch (e: Throwable) { e.javaClass.simpleName + " " + e.message }) }
// FILE: rlr5/log.kt
package rlr5
fun println(x: Any?) = log.line(x)
// FILE: finf1/main.kt
package finf1
fun a(c: C?): Int { c.use { if (it == null) return 1; println("in"); return 2 } }
fun b(c: C): Int { val r = c.use { if (it.n == "x") return 5; 7 }; return r + 1 }
fun c(c: C, d: C): String { c.use { d.use { return "both" } } }
fun d(l: Any): Int = synchronized(l) { if (l == "") return 3; 4 }
fun e(c: C): Int { for (i in 0..3) c.use { if (i == 1) return i } ; return -1 }
fun f(c: C) { c.use { return } }
fun g(c: C): Long { try { c.use { return System.nanoTime().coerceAtMost(4L) } } finally { println("outer") } }
fun h(c: C): Int { try { c.use { return 1 } } catch (e: IllegalStateException) { println("c " + e.message); return 9 } }
fun i(c: C): Int = 1 + c.use { if (it.n == "i") return 4; 3 }
fun j(c: C): String = "a" + 1 + c.use { if (it.n == "") return "early"; it.n }
fun main() { t { a(null) }; t { a(C("a")) }; t { b(C("x")) }; t { b(C("y")) }; t { c(C("1"), C("2")) }; t { d("") }; t { d("q") }; t { e(C("e")) }; t { f(C("f")) }; t { g(C("g")) }; t { h(C("h", true)) }; t { h(C("h")) }; t { i(C("i")) }; t { j(C("")) }; t { j(C("z")) }; t { c(C("1", true), C("2", true)) }
 val o = Any(); t { d(o) }; println(Thread.holdsLock(o)) }
fun t(f: () -> Any?) { println(try { f() } catch (e: Throwable) { e.javaClass.simpleName + " " + e.message }) }
class C(val n: String, val bad: Boolean = false) : java.io.Closeable { override fun close() { println("closed $n"); if (bad) error("close") } }
// FILE: finf1/log.kt
package finf1
fun println(x: Any?) = log.line(x)
// FILE: finf2/main.kt
package finf2
import java.util.concurrent.locks.*
import kotlin.concurrent.*
val l = ReentrantLock()
val rw = ReentrantReadWriteLock()
fun a(z: Boolean): Int { l.withLock { if (z) return 1 }; return 2 }
fun b(z: Boolean): Int { rw.write { if (z) return 1 }; return 2 }
fun c(z: Boolean): Int { rw.read { rw.read { if (z) return 1 } }; return 2 }
fun d(m: List<Int>): Int? { runCatching { return m[0] }.onFailure { return null }; return 5 }
fun e(m: List<Int>): String { val r = runCatching { m[0] }.getOrElse { return "none" }; return "r$r" }
fun main() { t { a(true) }; t { a(false) }; println(l.isLocked); t { b(true) }; t { b(false) }; println(rw.isWriteLocked); t { c(true) }; t { c(false) }; println(rw.readLockCount); t { d(listOf(1)) }; t { d(listOf()) }; t { e(listOf()) }; t { e(listOf(1)) } }
fun t(f: () -> Any?) { println(try { f() } catch (e: Throwable) { e.javaClass.simpleName + " " + e.message }) }
class C(val n: String, val bad: Boolean = false) : java.io.Closeable { override fun close() { println("closed $n"); if (bad) error("close") } }
// FILE: finf2/log.kt
package finf2
fun println(x: Any?) = log.line(x)
// FILE: finf3/main.kt
package finf3
import lib.*
fun a(z: Int): Int { twice(Res("r")) { println("body $it"); if (it == z) return it * 10; if (z == 3) error("three"); it }; return -1 }
fun b(z: Int): Int { nested(Res("r"), Res(if (z == 1) "x" else "q"), { println("end"); if (z == 2) return 77 }) { if (z == 0) throw RuntimeException("zero"); if (z == 5) return 55; z } ; return -2 }
fun c(z: Int): Int? { return catching { try { return z } finally { if (z == 1) throw Exception("mine") } } }
fun d(z: Int): Int? { try { catching { return z } } finally { if (z == 1) throw Exception("mine") }; return 3 }
fun g(z: Int): Int { val q = 5 + thrice { if (z == 1) return 8; z }; return q }
fun main() { for (i in 0..3) t { a(i) }; for (i in 0..5) t { b(i) }; for (i in 0..2) { t { c(i) }; t { d(i) } }; t { g(1) }; t { g(2) } }
fun t(f: () -> Any?) { println(try { f() } catch (e: Throwable) { e.javaClass.simpleName + " " + e.message }) }
class C(val n: String, val bad: Boolean = false) : java.io.Closeable { override fun close() { println("closed $n"); if (bad) error("close") } }
// FILE: finf3/log.kt
package finf3
fun println(x: Any?) = log.line(x)
// FILE: finf5/main.kt
package finf5
inline fun <T> my(c: C, f: () -> T): T { c.use { return f() } }
inline fun <T> my2(c: C, f: () -> T): T = c.use { f() }
inline fun my3(c: C, f: () -> Int): Int { try { c.use { if (it.n == "s") return 1; return f() } } finally { println("my3") } }
fun a(c: C): Int { my(c) { return 3 } }
fun b(c: C): Int { my2(c) { if (c.n == "q") return 3; 5 }; return 6 }
fun d(c: C): Int { my3(c) { if (c.n == "q") return 3; 5 }; return 6 }
fun main() { t { a(C("a")) }; t { my(C("b")) { 1 } }; t { b(C("q")) }; t { b(C("r")) }; for (n in listOf("s", "q", "z")) t { d(C(n)) } }
fun t(f: () -> Any?) { println(try { f() } catch (e: Throwable) { e.javaClass.simpleName + " " + e.message }) }
class C(val n: String, val bad: Boolean = false) : java.io.Closeable { override fun close() { println("closed $n"); if (bad) error("close") } }
// FILE: finf5/log.kt
package finf5
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("rlr1", "got a\ntrue\ntrue\nclass java.lang.String\nclass [Ljava.lang.String;\nclass java.lang.String\nfalse\nfalse\nclass java.lang.Integer\nclass [Ljava.lang.Integer;\nclass java.lang.Integer\ngot 4\ntrue\ntrue\nclass java.lang.Integer\nclass [Ljava.lang.Integer;\nclass java.lang.Integer\ngot [1]\ntrue\ntrue\ninterface java.util.List\nclass [Ljava.util.List;\ninterface java.util.List\ngot []\ntrue\ntrue\ninterface java.util.List\nclass [Ljava.util.List;\ninterface java.util.List\nfalse\ntrue\nclass java.lang.String\nclass [Ljava.lang.String;\nclass java.lang.String\nf\ntrue\ntrue\ninterface kotlin.jvm.functions.Function0\nclass [Lkotlin.jvm.functions.Function0;\ninterface kotlin.jvm.functions.Function0\nfalse\nfalse\ninterface kotlin.jvm.functions.Function1\nclass [Lkotlin.jvm.functions.Function1;\ninterface kotlin.jvm.functions.Function1\ntrue\ntrue\nclass [I\nclass [[I\nclass [I\ntrue\ntrue\nclass [Ljava.lang.String;\nclass [[Ljava.lang.String;\nclass [Ljava.lang.String;\ntrue\ntrue\nclass kotlin.Unit\nclass [Lkotlin.Unit;\nclass kotlin.Unit\n3\ntrue\ntrue\nclass kotlin.UInt\nclass [Lkotlin.UInt;\nclass kotlin.UInt\n") { rlr1.main() } +
        gives("rlr3", "Mytrue\ntrue\nMy1\nfalse\nnull\ntrue\n2\nrlr3.My\nMy2\nq\nMy3\n[lib.Conv<java.util.List<? extends java.lang.String>>]\n") { rlr3.main() } +
        gives("rlr5", "Listtrue\ntrue\n1\n") { rlr5.main() } +
        gives("finf1", "1\nin\nclosed a\n2\nclosed x\n5\nclosed y\n8\nclosed 2\nclosed 1\nboth\n3\n4\nclosed e\nclosed e\n1\nclosed f\nkotlin.Unit\nclosed g\nouter\n4\nclosed h\nc close\n9\nclosed h\n1\nclosed i\n4\nclosed \nearly\nclosed z\na1z\nclosed 2\nclosed 1\nIllegalStateException close\n4\nfalse\n") { finf1.main() } +
        gives("finf2", "1\n2\nfalse\n1\n2\nfalse\n1\n2\n0\n1\nnull\nnone\nr1\n") { finf2.main() } +
        gives("finf3", "body 1\nbody 2\nclose r\n-1\nbody 1\nclose r\n10\nbody 1\nbody 2\nclose r\n20\nbody 1\ncaught three\nclose r\nIllegalStateException three\nclose q\n0\n1\nin zero\nclose r\nend\nRuntimeException zero\nclose x\nx\nclose r\nend\n-2\nclose q\n0\n1\nclose r\nend\n77\nclose q\n0\n1\nclose r\nend\n-2\nclose q\n0\n1\nclose r\nend\n-2\nclose q\n0\n1\nclose r\nend\n55\n0\n0\nlib caught java.lang.Exception: mine\nnull\nException mine\n2\n2\nloop\n8\nloop\n7\n") { finf3.main() } +
        gives("finf5", "closed a\n3\nclosed b\n1\nclosed q\n3\nclosed r\n6\nclosed s\nmy3\n6\nclosed q\nmy3\n3\nclosed z\nmy3\n6\n") { finf5.main() }
    return failed.ifEmpty { "OK" }
}
