// K2: parameter 'a' is uninitialized here.
fun String.a() = 1
fun f(b: Int = a.a(), a: String = "") = b
