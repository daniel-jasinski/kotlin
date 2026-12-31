package forms.varargs1
suspend fun f(vararg a: Int): Int = a.size
open class A { open suspend fun g(vararg a: String): Int { return a.size }
  @JvmOverloads fun j(x: Int = 1, vararg a: String): Int = a.size
  companion object { @JvmStatic suspend fun s(vararg a: Int): Int { return a.size }
     @JvmStatic fun t(vararg a: Int) = a.size } }
interface I { suspend fun g(vararg a: String): Int = a.size
  fun h(vararg a: String): Int = a.size }
class B : A(), I { override suspend fun g(vararg a: String): Int = 1 }
class C : I
object O { @JvmStatic suspend fun s(vararg a: Int) = a.size }
fun q(): Int { fun l(vararg a: Int): Int { return a.size }
 return l(1) }
class D(i: I) : I by i
fun q2(k: Int): Int { fun l(vararg a: Int): Int { return a.size + k }
 suspend fun m(vararg a: Int): Int { return a.size + k }
 val z: suspend () -> Int = { m(1) }
 return l(1) + z.hashCode() }
inline fun i(vararg a: Int, f: () -> Unit) { f() }
class E1(vararg val a: Int) { constructor(s: String, vararg b: String) : this(b.size) }
