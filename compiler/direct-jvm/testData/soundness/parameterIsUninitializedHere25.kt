// K2: parameter 'a' is uninitialized here.
fun a() = 1
fun f(b: () -> Int = { a() }, a: () -> Int = { 1 }) = b
