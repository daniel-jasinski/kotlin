// K2: 'var h: Int' is deprecated. x.
class K { @Deprecated("x", level = DeprecationLevel.HIDDEN) val g: Int = 0; @Deprecated("x", level = DeprecationLevel.ERROR) var h: Int = 0 }
fun f(k: K) = k.h
