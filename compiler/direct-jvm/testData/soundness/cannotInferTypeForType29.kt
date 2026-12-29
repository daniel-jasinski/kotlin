// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
@DslMarker annotation class M
@M class A { val f: () -> Unit = {} }
@M class B
fun t(a: A) { with(a) { f(); with(B()) { f() } } }
