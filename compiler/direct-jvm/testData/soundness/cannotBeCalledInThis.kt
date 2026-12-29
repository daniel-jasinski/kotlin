// K2: 'fun a(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A { fun a() {} }
@M class B { fun b() {} }
fun a(f: A.() -> Unit) = A().f()
fun b(f: B.() -> Unit) = B().f()
fun t() { a { b { a() } } }
