// K2: parameter 'b' is uninitialized here.
val b = ""
fun foo(a: String = object { fun q() = b }.q(), b: String = "") {}
