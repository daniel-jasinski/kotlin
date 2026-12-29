// K2: argument type mismatch: actual type is 'Int', but 'String' was expected.
open class K @Deprecated("x", level = DeprecationLevel.HIDDEN) constructor(x: Int) { constructor(s: String) : this(1) }
fun f() = K("")
