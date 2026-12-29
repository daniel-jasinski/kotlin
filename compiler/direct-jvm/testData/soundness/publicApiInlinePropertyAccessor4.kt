// K2: public-API inline property accessor cannot access non-public-API property.
private val z = 1
val y inline get() = z
