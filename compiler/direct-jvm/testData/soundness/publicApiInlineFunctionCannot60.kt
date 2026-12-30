// K2: public-API inline function cannot access non-public-API property.
class O(internal val x: Int) { inline fun f() { val g = fun(): Int { return x }; g() } }
