// FILE: b4.kt
package b4

private class P(val n: Int)
private interface V { fun a(p: P): Int; val P.k: Int }
fun box(): String { val v = object : V { override fun a(p: P) = p.n; override val P.k get() = n; val pp = P(3) }
  class L { fun b(p: P) = p.n; val pq = P(1); inner class M(val z: P) }
  return if (v.a(P(1)) + L().b(P(2)) + v.pp.n + L().M(P(4)).z.n == 10) "OK" else "no" }

// FILE: b5.kt
package b5

private class P(val n: Int)
class Pub { fun f() = { object { fun g(p: P) = p } }().toString().length > 0 }
fun box() = if (Pub().f()) "OK" else "no"

// FILE: b6.kt
package b6

internal interface Val { val v: Int }
private interface H<T> { fun h(t: T): T = t }
private class Q
open class A : Val, H<Q> { override val v get() = 1 }
interface J
abstract class C : J
fun box() = if (A().v == 1) "OK" else "no"

// FILE: b9.kt
package b9

interface I { var s: String }
abstract class A : I { override lateinit var s: String; open lateinit var t: String }
open class B : A() { override var t: String = "K"; init { s = "O" } }
fun box() = B().let { it.s + it.t }

// FILE: b10.kt
package b10

class Reg<T>(val key: String) : kotlin.properties.ReadWriteProperty<Any, T?> { val m = java.util.IdentityHashMap<Any, Any?>()
  override fun getValue(thisRef: Any, property: kotlin.reflect.KProperty<*>): T? = m[thisRef] as T?
  override fun setValue(thisRef: Any, property: kotlin.reflect.KProperty<*>, value: T?) { m[thisRef] = value } }
var <D : CharSequence> D.attr: String? by Reg("a")
class W { var <D : CharSequence> D.attr2: Int? by Reg("a") ; fun f(): Int { "a".attr2 = 3; return "a".attr2!! } }
fun box(): String { val s = "zz"; s.attr = "OK"; return if (W().f() == 3) s.attr!! else "no" }

// FILE: b11.kt
package b11

class Reg<T>(val key: String) : kotlin.properties.ReadWriteProperty<Any, T?> { val m = java.util.IdentityHashMap<Any, Any?>()
  override fun getValue(thisRef: Any, property: kotlin.reflect.KProperty<*>): T? = m[thisRef] as T?
  override fun setValue(thisRef: Any, property: kotlin.reflect.KProperty<*>, value: T?) { m[thisRef] = value } }
var <D : CharSequence> D.attr: D? by Reg("a")
fun box(): String { val s = "zz"; s.attr = "OK"; return s.attr!! }

// FILE: b14.kt
package b14

@RequiresOptIn annotation class Int1
class C { @OptIn(Int1::class) val x: Int = 1; @Int1 fun reg(x: Int) { println(x) }
 @Int1 val y: Set<String>
    field: MutableSet<String> = mutableSetOf() }

// FILE: b16.kt
package b16

@Suppress("DEPRECATION_ERROR") fun f() = g()
@Deprecated("x", level = DeprecationLevel.ERROR) fun g() = "OK"
@Deprecated("x", level = DeprecationLevel.ERROR) interface DI
@Suppress("DEPRECATION_ERROR") class DC : DI
fun box() = f()

// FILE: b17.kt
package b17

inline fun a(f: () -> String = { "O" }, g: (String) -> String = String::lowercase, h: () -> Unit = {}): String { h(); return f() + g("K") }
fun box() = if (a() == "Ok" && a({ "x" }) == "xk") "OK" else a()

// FILE: box.kt
fun box(): String {
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    b9.box().let { if (it != "OK") return "b9: $it" }
    b10.box().let { if (it != "OK") return "b10: $it" }
    b11.box().let { if (it != "OK") return "b11: $it" }
    b16.box().let { if (it != "OK") return "b16: $it" }
    b17.box().let { if (it != "OK") return "b17: $it" }
    return "OK"
}
