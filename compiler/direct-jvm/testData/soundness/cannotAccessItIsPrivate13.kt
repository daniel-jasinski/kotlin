// K2: cannot access 'var l: MutableList<Any?>': it is private/*private to this*/ in 'A'.
class A<out T>(private var l: MutableList<@UnsafeVariance T>) { fun g(o: A<*>) { l = l; o.l } }
fun box(): String { A(mutableListOf(1)).g(A(mutableListOf(2))); return "OK" }
