// K2: conflicting overloads
fun f() { suspend fun g(a: Int) {}
fun g(a: Int) {} }
