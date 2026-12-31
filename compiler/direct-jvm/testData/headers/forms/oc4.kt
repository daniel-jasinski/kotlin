package forms.oc4
class C(@Deprecated("x", level = DeprecationLevel.HIDDEN) val a: Int = 1, val b: Int = 2)
fun f(c: C) = c.b
