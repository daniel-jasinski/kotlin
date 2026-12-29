// K2: argument type mismatch: actual type is 'Int', but 'Long' was expected.
class A(var v: Byte) { operator fun get(i: Long) = v; operator fun set(i: Long, n: Byte) { v = n } }
fun f(a: A) { a[0]++ }
