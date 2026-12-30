// K2: public-API inline property accessor cannot access non-public-API property.
class O(internal val x: Int) { inline val f: Any get() = object { fun g() = x } }
