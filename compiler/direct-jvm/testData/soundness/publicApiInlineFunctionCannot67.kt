// K2: public-API inline function cannot access non-public-API function.
internal fun x() = 1
inline fun f(): Any = object { init { x() } }
