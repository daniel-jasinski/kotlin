// K2: public-API inline function cannot access non-public-API inline function as it could transitively access non-public-API declarations.
class A { private inline fun q() = 1; inline fun r() = q() }
