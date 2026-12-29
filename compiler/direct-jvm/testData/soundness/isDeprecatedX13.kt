// K2: 'val <T> T.x: Int' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR, ) val <T> T.x: Int get() = 1
fun f() = 1.x
