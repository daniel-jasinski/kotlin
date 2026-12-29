// K2: 'fun A.a(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A
@M class B
fun A.a() {}
fun a(f: A.() -> Unit) = A().f()
fun b(f: B.() -> Unit) = B().f()
fun t() { a { b { a() } } }
