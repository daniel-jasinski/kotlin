// K2: public-API inline function cannot access non-public-API function.
@PublishedApi internal class K { fun g() = 1; internal fun h() = 1; @PublishedApi internal val v = 1; private val z = 1 }
inline fun f() = K().h()
