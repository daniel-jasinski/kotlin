package forms.oh10
data class C(@Deprecated("x", level = DeprecationLevel.ERROR) val a: Int = 1, val b: Int = 2)
fun f(c: C) = c.copy(b = 3)
fun g(c: C) = c.copy(a = 3)
