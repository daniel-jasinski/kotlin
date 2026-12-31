package forms.oc15
class C(@get:Deprecated("x", level = DeprecationLevel.ERROR) val a: Int = 1, val b: Int = 2)
fun f(c: C) = c.b
