// FILE: a.kt
package a
open class B { protected val p: String = "pp"; protected open fun m() = 1; protected var v = 3; protected fun Int.x() = this + 1 }
open class C : B() {
  private var h = 10
  internal inline fun <R> w(b: (Int) -> R): R { v += p.length + m() + 5.x(); h++; return b(v + h) }
  internal inline val q: Int get() = m() + v
  override fun m() = super.m() + 1
  protected inline fun k(o: C): Int { return o.m() + m() + p.length }
  fun own() = w { it + m() } + q
}

// FILE: b.kt
package b
import a.C
class E : C() { fun q1() = w { it + 1 + m() } ; fun r() = C().w { it + m() } ; override fun m() = 100; fun s() = k(this) ; fun t() = object { val x = w { it + m() } }.x; fun u() = { k(this) }() }

fun box(): String {
    val c = C()
    val e = E()
    val all = listOf(c.w { it + 1 }, c.q, e.q1(), e.r(), e.s(), e.t(), e.u(), c.own(), c.w { it } + e.w { it })
    return if (all == listOf(25, 15, 223, 124, 202, 331, 202, 62, 386)) "OK" else all.toString()
}
