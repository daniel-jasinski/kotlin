// K2: unresolved reference '+='.
class A(var v: Int) { operator fun get(i: Long) = v; operator fun set(i: Int, n: Int) { v = n } }
fun box(): String { val a = A(1); a[0] += 1; return if (a[0] == 2) "OK" else "F" }
