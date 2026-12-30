// K2: public-API inline function cannot access non-public-API property.
class O(internal val x: Int) { inline fun f(): Any = object { fun g() = object { fun h() = x } } }
