// K2: public-API inline function cannot access non-public-API function.
internal fun g() = 1
inline fun f() = g()
