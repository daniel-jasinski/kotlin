// K2: 'val a: Int' is deprecated. x.
data class C(@Deprecated("x", level = DeprecationLevel.ERROR) val a: Int = 1, val b: Int = 2) { val q = a }
