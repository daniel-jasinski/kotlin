// K2: unresolved reference 'a'.
interface I { val a: Int }
class C(@Deprecated("x", level = DeprecationLevel.HIDDEN) override val a: Int = 1) : I
fun f(c: C) = c.a
