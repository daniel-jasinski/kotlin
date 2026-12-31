// K2: unresolved reference 'a'.
class C(@Deprecated("x", level = DeprecationLevel.HIDDEN) val a: Int = 1, val b: Int = 2) { init { println(a) } }
