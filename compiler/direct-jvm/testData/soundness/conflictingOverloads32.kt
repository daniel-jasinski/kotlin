// K2: conflicting overloads:
fun g() { context(a: Int, b: String) fun f() = 1
context(b: String, a: Int) fun f() = 1 }
