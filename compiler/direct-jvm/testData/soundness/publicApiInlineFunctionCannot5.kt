// K2: public-API inline function cannot access non-public-API constructor.
internal class K { @PublishedApi internal fun f() = 1 }
inline fun g() = K().f()
