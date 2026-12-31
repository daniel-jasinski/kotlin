// K2: parameter 'a' is uninitialized here.
fun f(b: Int = a(), a: () -> Int = { 1 }) = b
