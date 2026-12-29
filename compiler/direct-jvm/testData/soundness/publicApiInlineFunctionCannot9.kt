// K2: public-API inline function cannot access non-public-API function.
annotation class PublishedApi
@PublishedApi internal fun g() = 1
inline fun f() = g()
