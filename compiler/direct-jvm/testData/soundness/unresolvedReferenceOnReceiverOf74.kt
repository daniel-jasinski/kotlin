// K2: unresolved reference 'foo' on receiver of type 'Nothing'.
fun f(a: Nothing?) { if (a is String) { a.foo() } }
