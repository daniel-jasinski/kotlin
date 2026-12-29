// K2: 'fun Int.a(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A { fun Int.a() {} }
@M class B
fun a(f: A.() -> Unit) = A().f()
fun b(f: B.() -> Unit) = B().f()
fun t() { a { b { 1.a() } } }
