// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
class A { inner protected class Inner(val r: Int) }
fun box(): String { val x = (A::Inner)((::A)(), 111).r; return "OK" }
