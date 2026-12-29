// K2: type mismatch: inferred type is 'CapturedType(in T)', but 'T' was expected.
class T; class D
class B<V> { fun r(v: V): V = v }
fun <P> build(i: B<in P>.() -> Unit): B<P> = null!!
fun f() { build { if (true) r(T()) else D() } }
