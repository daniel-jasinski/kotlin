// K2: public-API inline function cannot access non-public-API function.
internal fun h() = 1
@PublishedApi internal inline fun g() = h()
