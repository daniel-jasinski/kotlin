// K2: 'fun a(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M open class T
class A : T() { fun a() {} }
class B : T()
fun a(f: A.() -> Unit) = A().f()
fun b(f: B.() -> Unit) = B().f()
fun t() { a { b { a() } } }
