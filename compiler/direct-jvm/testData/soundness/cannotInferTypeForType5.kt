// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
interface A; interface C; class B : A, C; fun g(x: A) = 1; fun g(x: C) = "s"
fun f() { println(listOf(B()).map(::g)) }
