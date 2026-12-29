// K2: 'val p: Int' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A { val p = 1; var q = 2 }
@M class B { fun b() {} }
fun a(f: A.() -> Unit) = A().f()
fun b(f: B.() -> Unit) = B().f()
fun t() { a { b { println(p) } } }
