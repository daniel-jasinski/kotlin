// K2: public-API inline function cannot access non-public-API property.
private val id = 1
inline fun box() = ::id
