// K2: parameter 'b' is uninitialized here.
val b = ""
fun t() { fun foo(a: String = b, b: String = "") {} }
