// FILE: a1.kt
package a1

fun f(l: List<Int>): Int { var s = 0; @Suppress("UNCHECKED_CAST") for (i in l) { s += i }; if (s > 0) { @Suppress("X") while (s < 10) s++ }; return s }
fun box(): String = if (f(listOf(1, 2)) == 10) "OK" else "no"

// FILE: a2.kt
package a2

class M { val m = HashMap<String, String>(); var t = false
  fun set(k: String, v: String) = when (k) { "a" -> m[k] = v; "b" -> { m[k] = v + v }; else -> t = true }
  fun g(b: Boolean) = when { b -> Unit; t -> t = false; else -> set("a", "O") }
  fun h(v: Any?): Unit = when (v) { true -> t = true; else -> {} }
  fun plus(l: MutableList<Int>, i: Int?) = when (i) { null -> m["z"] = "1"; else -> l += i }
}
fun box(): String { val m = M(); m.set("a", "x"); m.g(false); m.g(true); m.set("b", "K"); m.h(true); val l = mutableListOf<Int>(); m.plus(l, 1); return if (l.size == 1) m.m["a"]!! + m.m["b"]!!.drop(1) else "no" }

// FILE: a3.kt
package a3

var t = 0
fun f(b: Boolean) = if (b) t = 1 else t = 2

// FILE: a4.kt
package a4

var t = 0
fun f(b: Boolean) { val x = when { b -> t = 1; else -> t = 2 } }

// FILE: a5.kt
package a5

var t = 0
fun f(b: Boolean) { b.let { when { it -> t = 1; else -> t = 2 } } }
fun g(b: Boolean?) { b?.let { when (it) { true -> t += 1; else -> t++ } } }
fun box(): String { f(true); g(true); return if (t == 2) "OK" else "no" }

// FILE: a6.kt
package a6

class C(val s: String)
val C.rep get() = rep(false)
fun C.rep(b: Boolean): String = s + b
val x by lazy { x("OK") }
fun x(s: String): String = s
class D { private val u by lazy { u(1) }
  private val v by lazy(LazyThreadSafetyMode.NONE) { "a".v() }
  fun r() = u + v }
fun u(i: Int): Int = i
fun String.v(): Int = length
fun box(): String = if (C("a").rep == "afalse" && D().r() == 2) x else "no"

// FILE: a7.kt
package a7

abstract class A { abstract val k: String; abstract fun f(): String }
class B : A() { override val k get() = error("x"); override fun f() = error("y") }
fun box(): String { try { B().k } catch (e: IllegalStateException) { return "OK" }; return "no" }

// FILE: a9.kt
package a9

class E(m: String) : Exception(m)
fun Throwable.w(): E = E("OK").apply { stackTrace = this@w.stackTrace }
fun box(): String { val e = RuntimeException().w(); return e.message!! }

// FILE: b1.kt
package b1

import kotlin.reflect.KProperty
abstract class H { val d = HashMap<String, Any?>() }
class P<in T : H, R>(val default: R) {
  operator fun getValue(t: T, p: KProperty<*>): R { return if (p.name in t.d) t.d[p.name] as R else default }
  operator fun setValue(t: T, p: KProperty<*>, v: R) { t.d[p.name] = v } }
class N : H()
var N.a: String? by P(default = null)
var N.b: List<String> by P(emptyList())
var N.c by P(1)
fun box(): String { val n = N(); if (n.a != null || n.b.size != 0) return "no"; n.a = "OK"; n.c = 2; return n.a!! }

// FILE: b4.kt
package b4

sealed class S; class S1(val l: List<String>) : S(); object S2 : S()
inline fun <T> act(f: () -> T): T = f()
class E1
fun f(deep: Boolean, s: S): List<Pair<String, Int>> = act { return@act when (s) { is S1 -> { val c = s.l.map { it.trim() }; when { deep -> c.mapNotNull { if (it == "z") return@mapNotNull null; it to when { deep -> 1; else -> 2 } }; else -> emptyList() } }; is S2 -> emptyList() } }
fun box(): String = if (f(true, S1(listOf("a", "z"))).size == 1) "OK" else "no"

// FILE: b5.kt
package b5

class LV<T>(var i: () -> T) { operator fun getValue(a: Any?, p: Any?): T = i(); operator fun setValue(a: Any?, p: Any?, t: T) { i = { t } } }
fun <T> lazyVar(l: Any, i: () -> T): LV<T> = LV(i)
class Q(val b: List<String>?) { var a: List<Int> by lazyVar(this) { b?.mapNotNullTo(mutableListOf(), String::toIntOrNull) ?: mutableListOf() } }
fun box(): String = if (Q(listOf("1", "x")).a.size == 1 && Q(null).a.size == 0) "OK" else "no"

// FILE: b6.kt
package b6

fun f(b: Boolean): List<String> { var p: List<String>; if (b) { p = emptyList() } else { p = mutableListOf(); p.add("a"); p = (p as ArrayList).also { it.trimToSize() } }; return p }
fun box(): String = if (f(false).size == 1) "OK" else "no"

// FILE: b7.kt
package b7

interface I { val i: Int }
abstract class Sy<E : I> { abstract val fir: E }
abstract class CL<D : I> : Sy<D>()
class RC(override val i: Int) : I
class CS(override val fir: RC) : CL<RC>()
fun f(s: Sy<*>): Int { if (s is CL) { return s.fir.i }; return 0 }
fun <T : I> g(s: Sy<T>): Int = when (s) { is CL -> s.fir.i; else -> 0 }
fun box(): String = if (f(CS(RC(2))) + g(CS(RC(1))) == 3) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b7.box().let { if (it != "OK") return "b7: $it" }
    return "OK"
}
