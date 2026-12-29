// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
class A { fun foo() = 1; fun B.bar() = 3 }
class B { fun foo() = 2; fun A.bar() = 4 }
fun t(a: A, b: B?) { with(b) { with(a) { bar() } } }
