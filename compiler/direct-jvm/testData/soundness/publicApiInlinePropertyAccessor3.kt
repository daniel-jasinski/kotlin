// K2: public-API inline property accessor cannot access non-public-API property.
class C { companion object { private const val K = 1; inline val x get() = K } }
