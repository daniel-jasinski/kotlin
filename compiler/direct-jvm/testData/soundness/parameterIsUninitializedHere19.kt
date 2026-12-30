// K2: parameter 'b' is uninitialized here.
class L { val b = ""
fun foo(a: String = b, b: String = "") {} }
