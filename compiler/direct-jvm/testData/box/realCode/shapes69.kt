// FILE: a1.kt
package a1

class St(val a: Int, val b: String)
class C(val s: St) { val x: Int; val y: String
  init { s.let { x = it.a; y = it.b } }
  fun r() = y + x }
fun box() = if (C(St(1, "O")).r() == "O1") "OK" else "F"

// FILE: a2.kt
package a2

class Sc { fun v(i: Int) = "v$i" }
class C(b: Sc, k: Boolean) { val x: String; private val own: Boolean; val z: String?
  init { with(b) { with(k.toString()) { x = v(1) + this; if (k) { own = false; z = null } else { own = true; z = x } } } }
  val w = x.let { if (own) it + "1" else it } }
fun box() = if (C(Sc(), true).w == "v1true" && C(Sc(), false).w == "v1false1") "OK" else "F"

// FILE: a3.kt
package a3

interface E { var id: E }
class C : E { override var id: E = this; val nn = 1 }
fun box() = if ((C().id as C).nn == 1) "OK" else "F"

// FILE: a4.kt
package a4

class C(val a: String, val b: Int?) { private val hashCode = (a.hashCode() * 31 + b.hashCode()) * 31; override fun hashCode() = hashCode }
fun box() = if (C("a", 1).hashCode() == (97 * 31 + 1) * 31) "OK" else "F"

// FILE: a5.kt
package a5

class Cfg; fun Cfg.ver() = "OK"
open class C(c: Cfg) { val ver: String = c.ver(); private val ver2 = c.ver() }
fun box() = C(Cfg()).ver

// FILE: a6.kt
package a6

class Se; class K; fun Se.ncs(k: K): String? = "OK"
class C(val s: Se, private val k: K, private val l: List<String>?) { private val ncs: String? = if (l != null) lz(s, k, l) else { s.ncs(k) }
  fun r() = ncs }
fun lz(s: Se, k: K, l: List<String>) = "F"
fun box() = C(Se(), K(), null).r()!!

// FILE: a7.kt
package a7

class C { val e: List<Int>; var m: String? = null
  init { val b = java.lang.StringBuilder("x"); try { e = try { listOf(1) } catch (x: Exception) { emptyList() }; m = e.singleOrNull { it == 1 }?.let(Int::toString) } finally { b.append("y") } } }
fun box() = if (C().m == "1") "OK" else "F"

// FILE: b1.kt
package b1

import java.io.Closeable
class RF(val s: String) : Closeable { override fun close() {} }
class C { val e: Int; var m: String?
  init { RF("OK").use { r -> e = r.s.length; m = r.s } } }
fun box() = C().m!!

// FILE: b5.kt
package b5

class C(k: Boolean) { val a: String
  init { "".apply { this@C.a = "OK" } } }
fun box() = C(true).a

// FILE: b6.kt
package b6

class C(k: Boolean) { val a: () -> String; val b = "OK"
  init { a = { b } } }
fun box() = C(true).a()

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    b6.box().let { if (it != "OK") return "b6: $it" }
    return "OK"
}
