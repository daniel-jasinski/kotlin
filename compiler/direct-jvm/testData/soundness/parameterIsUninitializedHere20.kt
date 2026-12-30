// K2: parameter 'b' is uninitialized here.
val b = ""
open class P(x: String)
class C(a: String = b, b: String = "") : P(b)
