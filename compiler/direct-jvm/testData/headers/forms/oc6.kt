package forms.oc6
class C(@property:Deprecated("x", level = DeprecationLevel.ERROR) val a: Int = 1, val b: Int = 2)
fun f(c: C) = c.b
