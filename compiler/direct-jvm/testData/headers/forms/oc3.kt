package forms.oc3
class C(@Deprecated("x", level = DeprecationLevel.ERROR) val a: Int = 1, val b: Int = 2)
fun f() = C(a = 1)
