@[Deprecated("", level = DeprecationLevel.HIDDEN) Suppress("x")] fun f() = 1
fun f(vararg x: Int) = ""
val x: String = f()
