// K2: public-API inline function cannot access non-public-API property.
class B { private object P { val x = 1 } ; inline fun f() { P.x } }
