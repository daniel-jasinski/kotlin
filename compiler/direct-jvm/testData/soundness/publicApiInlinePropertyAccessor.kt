// K2: public-API inline property accessor cannot access non-public-API property.
private val p = 1
inline val x get() = p
