package forms.oc12
data class C(@Deprecated("x", level = DeprecationLevel.ERROR) val a: Int = 1, val b: Int = 2)
fun f(c: C) { val (x, y) = c }
