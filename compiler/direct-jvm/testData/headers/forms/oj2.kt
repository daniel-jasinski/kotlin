package forms.oj2
data class C(@Deprecated("old", level = DeprecationLevel.HIDDEN) val b: Int = 1, val c: Int = 3)
fun f() { val (x, y) = C(b = 5).copy(c = 9) }
