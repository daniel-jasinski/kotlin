// K2: public-API inline function cannot access non-public-API constructor.
class K internal constructor(@PublishedApi internal val x: Int)
inline fun g() = K(1).x
