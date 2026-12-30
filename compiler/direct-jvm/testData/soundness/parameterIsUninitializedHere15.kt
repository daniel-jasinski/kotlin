// K2: parameter 'b' is uninitialized here.
val b = ""
interface I { fun foo(a: String = b, b: String = "") }
