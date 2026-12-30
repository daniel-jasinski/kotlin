// K2: public-API inline function cannot access non-public-API property.
class O(private val x: Int) { inline fun f() = object { fun r() { class L { fun g() = x } } } }
