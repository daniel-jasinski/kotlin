// K2: cannot infer type for type parameter 'V'. Specify it explicitly.
fun foo(x: (Int) -> Unit) {}
class A { fun bar() {} }
fun m(a: A?, y: Nothing) { foo { a?.bar() ?: y.get(0) } }
