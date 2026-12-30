// K2: parameter 'b' is uninitialized here.
val b = 1
fun foo(a: String = "$b", b: String = "") {}
