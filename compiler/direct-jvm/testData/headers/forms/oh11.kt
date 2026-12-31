package forms.oh11
data class C(@Deprecated("x", level = DeprecationLevel.HIDDEN) val a: Int = 1, val b: Int = 2)
fun f(c: C) = c.copy(b = 3)
fun g(c: C) = c.component1()
