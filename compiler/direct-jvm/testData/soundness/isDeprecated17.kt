// K2: 'constructor(x: Int): P' is deprecated.
class P @Deprecated("", level = DeprecationLevel.ERROR) constructor(val x: Int) { constructor() : this(1) }
fun f() = P(1)
