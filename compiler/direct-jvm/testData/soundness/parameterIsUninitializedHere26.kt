// K2: parameter 'a' is uninitialized here.
fun a(x: Any) = 1
fun f(b: Int = a(a), a: Int = 1) = b
