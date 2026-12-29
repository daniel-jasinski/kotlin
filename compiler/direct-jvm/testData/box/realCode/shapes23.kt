// FILE: c1.kt
package c1

import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun isStr(x: Any?): Boolean { contract { returns(true) implies (x is String) }; return x is String }
@OptIn(ExperimentalContracts::class)
fun Any?.isNo(): Boolean { contract { returns(false) implies (this@isNo != null) }; return this == null }
fun box(): String {
    val a: Any? = "O"; val b: String? = "K"
    if (!isStr(a)) return "no"
    if (b.isNo()) return "no2"
    return a.substring(0) + b.length.let { b }
}

// FILE: c2.kt
package c2

import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
inline fun <T> once(f: () -> T): T { contract { callsInPlace(f, InvocationKind.EXACTLY_ONCE) }; return f() }
@OptIn(ExperimentalContracts::class)
fun later(f: () -> Unit) { contract { callsInPlace(f, InvocationKind.EXACTLY_ONCE) }; f() }
fun box(): String {
    val x: String
    once { x = "O" }
    val y: String
    later { y = "K" }
    return x + y
}

// FILE: c3.kt
package c3

import kotlin.contracts.*
class P(val v: Any?) { }
@OptIn(ExperimentalContracts::class)
val Any?.str: Boolean get() { contract { returns(true) implies (this@str is String) }; return this is String }
fun box(): String { val a: Any = "OK"; return if (a.str) a.substring(0) else "no" }

// FILE: c4.kt
package c4

import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun both(a: String?, b: Any?): Boolean { contract { returns(true) implies (a != null && b is Int) }; return a != null && b is Int }
@OptIn(ExperimentalContracts::class)
fun either(a: Any?, b: Boolean): Boolean { contract { returns(true) implies (a is String || a is Int) ; returns(false) implies (!b) }; return a is String || a is Int }
@OptIn(ExperimentalContracts::class)
fun nn(a: String?): String? { contract { returnsNotNull() implies (a != null) }; return a }
@OptIn(ExperimentalContracts::class)
fun need(b: Boolean) { contract { returns() implies b }; if (!b) throw IllegalStateException() }
fun box(): String {
    val a: String? = "O"; val b: Any? = 1
    if (!both(a, b)) return "1"
    val s = a.length + b.plus(1)
    if (s != 3) return "2"
    val c: String? = "K"
    if (nn(c) == null) return "3"
    val d = c.length
    val e: Any? = "x"
    need(e is String)
    return if (either(e, true)) a + c + e.length.toString().drop(1) else "no"
}

// FILE: c5.kt
package c5

import kotlin.contracts.*
sealed interface S { val n: Int }
class A(override val n: Int) : S
class B<T>(override val n: Int, val t: T) : S
@OptIn(ExperimentalContracts::class)
fun <T> S.isB(t: T): Boolean { contract { returns(true) implies (this@isB is B<*>) }; return this is B<*> }
class M {
    @OptIn(ExperimentalContracts::class)
    fun ok(x: Any?): Boolean { contract { returns(true) implies (x is A); returns(false) implies (x !is A) }; return x is A }
}
fun box(): String { val s: S = B(3, "OK"); val a: Any = A(4); if (!M().ok(a)) return "a"; if (a.n != 4) return "b"; return if (s.isB(1)) s.t.toString() else "no" }

// FILE: c6.kt
package c6

import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun Any?.isNo(): Boolean { contract { returns(false) implies (this@isNo != null) }; return this == null }
@OptIn(ExperimentalContracts::class)
fun CharSequence?.fine(): Boolean { contract { returns(true) implies (this@fine is String) }; return this is String }
fun f(s: String?): Int { if (s.isNo()) return 0; return s.length }
fun g(s: CharSequence?): Int { val t = s; if (t?.fine() == true) return t.substring(1).length; return 0 }
fun box(): String { val ok = "x".isNo(); return if (f("ab") == 2 && !ok && g("abc") == 2) "OK" else "no" }

// FILE: c7.kt
package c7

import kotlin.contracts.*
fun contract(f: () -> String): String = f()
fun box(): String { val a = contract { "OK" }; return a }

// FILE: c9.kt
package c9

import kotlin.contracts.*
class C { val x: Any? = "OK"
  @OptIn(ExperimentalContracts::class)
  context(s: String?) fun ok(a: Any?): Boolean { contract { returns(true) implies (a is String && s != null) }; return a is String && s != null }
  fun f(a: Any?, z: String?): String { with(z) { return if (ok(a)) a.substring(0) else "no" } }
}
fun box(): String = C().f("OK", "")

// FILE: c10.kt
package c10

import kotlin.contracts.*
open class K { fun isL(): Boolean { return this is L } }
class L(val s: String) : K()
class Q { val k: K = L("OK") }
@OptIn(ExperimentalContracts::class)
fun K.asL(): Boolean { contract { returns(true) implies (this@asL is L) }; return this is L }
@OptIn(ExperimentalContracts::class)
fun K?.check(): Unit { contract { returns() implies (this@check is L) }; this as L }
fun box(): String { val q = Q(); if (!q.k.asL()) return "no"; val s = q.k.s; val z: K? = q.k; z.check(); return z.s.take(1) + s.drop(1) }

// FILE: box.kt
fun box(): String {
    c1.box().let { if (it != "OK") return "c1: $it" }
    c2.box().let { if (it != "OK") return "c2: $it" }
    c3.box().let { if (it != "OK") return "c3: $it" }
    c4.box().let { if (it != "OK") return "c4: $it" }
    c5.box().let { if (it != "OK") return "c5: $it" }
    c6.box().let { if (it != "OK") return "c6: $it" }
    c7.box().let { if (it != "OK") return "c7: $it" }
    c9.box().let { if (it != "OK") return "c9: $it" }
    c10.box().let { if (it != "OK") return "c10: $it" }
    return "OK"
}
