// K2: public-API inline function cannot access non-public-API property.
class O<T>(internal val x: T) { inline fun f(): Any = object { fun g() = x } }
