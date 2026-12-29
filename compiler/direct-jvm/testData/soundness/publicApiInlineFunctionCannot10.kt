// K2: public-API inline function cannot access non-public-API property accessor.
class K { @PublishedApi internal var x = 1
 private set }
inline fun g(k: K) { k.x = 1 }
