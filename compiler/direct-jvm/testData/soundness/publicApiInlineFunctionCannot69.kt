// K2: public-API inline function cannot access non-public-API property.
class O<T>(internal val x: T) { inline fun f() = object { fun r() { class L { fun g() = x } } } }
