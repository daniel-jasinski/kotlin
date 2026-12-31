// K2: 'val a: Int' is deprecated. x.
class C(@Deprecated("x", level = DeprecationLevel.ERROR) val a: Int = 1, val b: Int = 2)
fun f(c: C) = c.a
