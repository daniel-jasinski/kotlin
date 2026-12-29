// K2: no value passed for parameter 'x'.
class P(val x: Int) { @Deprecated("", level = DeprecationLevel.HIDDEN) constructor() : this(1) }
fun f() = P()
