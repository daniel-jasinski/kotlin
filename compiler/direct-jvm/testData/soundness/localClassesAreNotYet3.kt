// K2: local classes are not yet supported in inline functions.
internal fun x() = 1
inline fun f(): Any { class L(val z: Int = x()); return L() }
