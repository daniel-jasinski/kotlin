// WITH_STDLIB
interface P { @JvmSynthetic fun f(g: (String) -> Unit); @get:JvmSynthetic val v: Int; @set:JvmSynthetic var w: String }
class A : P { override fun f(g: (String) -> Unit) = g("a"); override val v = 3; override var w = "w" }
abstract class B<T> { @JvmSynthetic abstract fun h(t: T): T }
class C : B<Int>() { override fun h(t: Int) = t + 1 }
interface D : P { override fun f(g: (String) -> Unit) = g("d") }
class E(override var w: String) : D { override val v get() = 9 }
fun u(p: P): String { var r = ""; p.f { r += it }; p.w += "!"; return r + p.v + p.w }
fun all() = u(A()) + C().h(1) + u(E("e")) + P::class.java.declaredMethods.map { it.name + it.isSynthetic + java.lang.reflect.Modifier.isAbstract(it.modifiers) }.sorted() + B::class.java.declaredMethods.map { it.name + it.isSynthetic }
fun box(): String = all().let { if (it == "a3w!2d9e![ftruetrue, getVtruetrue, getWfalsetrue, setWtruetrue][htrue]") "OK" else it }
