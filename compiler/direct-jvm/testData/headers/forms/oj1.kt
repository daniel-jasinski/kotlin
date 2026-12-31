package forms.oj1
data class C(@Deprecated("old", level = DeprecationLevel.ERROR) val a: Int = 1, val c: Int = 3)
fun f() { val (x, y) = C().copy(c = 9) }
