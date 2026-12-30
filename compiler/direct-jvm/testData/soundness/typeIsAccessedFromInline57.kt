// K2: 'internal' type 'K' is accessed from 'public' inline declaration.
internal open class K
inline fun f(): Any = object : K() { }
