// K2: one type argument expected for 'class Foo<T> : Any'.
class Foo<T>(val z: T) { private typealias M<K> = Map<K, String>; typealias L = List<Int>
  class N(val s: String) { companion object { fun mk() = N("K") } }
  typealias NN = N
  private fun f(m: M<Int>) = m[1]!!
  fun g(): String = f(mapOf(1 to "O")) + NN("K").s
  val l: L = listOf(1) 
  fun h() = NN.mk().s }
fun box(): String { val x: Foo.L = listOf(2); val f = Foo(3); return if (x.size == 1 && f.l.size == 1 && Foo.NN("a").s == "a" && f.h() == "K" && Foo.NN.mk().s == "K" && listOf("t").map(Foo::NN)[0].s == "t") f.g() else "no" }
