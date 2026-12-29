// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
class A { inner protected class I(val r: Int) }
fun f() = (A::I)(A(), 1)
