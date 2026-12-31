// K2: conflicting overloads:
class C { context(a: Int, b: String) fun f() = 1
@JvmName("x") context(b: String, a: Int) fun f() = 1 }
