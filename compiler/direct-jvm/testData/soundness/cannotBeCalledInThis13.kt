// K2: 'fun invoke(p1: A): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A { operator fun invoke() {} }
@M class B
fun t(f: A.() -> Unit, a: A) { with(a) { f(); with(B()) { f() } } }
