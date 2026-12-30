// K2: public-API inline function cannot access non-public-API property.
internal val Int.t: Int get() = this * 3
inline fun test(p: Int): Int = p.t
