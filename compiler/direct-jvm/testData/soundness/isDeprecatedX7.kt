// K2: 'constructor(x: Int): K' is deprecated. x.
open class K @Deprecated("x", level = DeprecationLevel.ERROR) constructor(x: Int); class D : K(1)
