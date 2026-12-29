// FILE: a1.kt
package a1

open class Ty(val n: String); class Tp(n: String) : Ty(n)
val <T : Ty> T.ub: String get() = "generic"
val Ty.ub: Int get() = 1
fun box(): String { val x: Ty = Tp("a"); return if (x.ub + 1 == 2) "OK" else "F" }

// FILE: a2.kt
package a2

class Dur(val s: String)
val Int.seconds: Dur get() = Dur("OK")
val Long.seconds: Dur get() = Dur("L")
val Double.seconds: Dur get() = Dur("D")
fun box() = 5.seconds.s

// FILE: a3.kt
package a3

import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration
fun f(d: Duration = 5.seconds) = d.toString()
fun box() = if (f() == "5s" && 5L.seconds.toString() == "5s") "OK" else f()

// FILE: a4.kt
package a4

abstract class Fac {
    abstract fun <K : Any, V, C> create(f: (K, C) -> V): String
    abstract fun <K : Any, V, C> create(f: (K, C) -> V, g: Int, h: (K, C) -> V): String
}
inline fun <K : Any, V> Fac.create(crossinline f: (K) -> V): String = create<K, V, Nothing?> { k, _ -> f(k) }
class Imp : Fac() {
    override fun <K : Any, V, C> create(f: (K, C) -> V): String = "OK"
    override fun <K : Any, V, C> create(f: (K, C) -> V, g: Int, h: (K, C) -> V): String = "F"
}
class U(val fac: Fac) {
    private val c = fac.create(::comp)
    private fun comp(s: String): Int = s.length
    fun r() = c
}
fun box() = U(Imp()).r()

// FILE: a5.kt
package a5

inline fun <T, reified S : T> MutableList<T>.tsf(t: (S) -> List<S>?) { for (i in this) if (i is S) t(i) }
abstract class Lo { abstract fun lo(d: CharSequence): List<CharSequence>? }
class Li : Lo() { var n = ""; override fun lo(d: CharSequence): List<CharSequence>? { n += d; return null } }
fun box(): String { val l = Li(); val m: MutableList<Any> = mutableListOf("OK"); m.tsf(l::lo); return l.n }

// FILE: a6.kt
package a6

sealed class Ex { class I(val a: Ex, val b: Ex) : Ex(); object A : Ex() }
fun box(): String { val l: List<Ex> = listOf(Ex.A, Ex.A); return if (l.reduce(Ex::I) is Ex.I) "OK" else "F" }

// FILE: a7.kt
package a7

class Ctx; interface Pass; interface MPass
class L1(val c: Ctx) : Pass; class L2(c: Ctx, flag: Boolean = false) : Pass; class L3(val c: Ctx) : Pass { constructor(c: Ctx, x: Int) : this(c) }
fun <C> phases(vararg p: ((C) -> Pass)?): List<Pass> = emptyList()
val x: List<Pass> = phases(::L1, ::L2, ::L3)
val y = phases(::L1, ::L2, ::L3)
val z = phases<Ctx>(::L1, ::L2, ::L3)
fun box() = if (y.isEmpty()) "OK" else "F"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    return "OK"
}
