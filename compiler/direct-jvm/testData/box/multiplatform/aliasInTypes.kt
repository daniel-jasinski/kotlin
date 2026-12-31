// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class Sb() { fun append(s: String): Sb; override fun toString(): String }
typealias T = Sb
fun f(b: Sb): Sb = b.append("x").append("y")
fun g(b: Sb) = b.append("x")
fun h() = Sb()
fun i(b: T): List<T>? = listOf(b)
fun Sb.j() = this
val k: Sb = Sb()
class H(val s: Sb) { var q = s; fun r(a: Array<Sb>) = a[0] }
expect interface Mp<K, V> { fun size(): Int }
fun <K> l(m: Mp<K, Int>) = m

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual typealias Sb = java.lang.StringBuilder
interface Mq<K, V> { fun size(): Int }
actual typealias Mp<K, V> = Mq<K, V>
fun z(b: Sb) = h()
fun result(): String = f(Sb()).toString() + H(Sb()).s + g(z(Sb()))

fun box(): String = result().let { if (it == "xyx") "OK" else it }
