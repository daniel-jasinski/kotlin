// K2: conflicting overloads:
context(a: Int, b: String) fun f() = 1
@JvmName("x") context(b: String, a: Int) fun f() = 1
