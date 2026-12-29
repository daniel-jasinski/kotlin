// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
class A { fun a() {} }
fun u(b: A) { with(A()) { context(b) { ::a } } }
