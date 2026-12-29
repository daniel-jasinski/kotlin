// K2: public-API inline function cannot access non-public-API property.
class A { internal val x = 1
 inline fun q() = x }
