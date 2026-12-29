// K2: public-API inline function cannot access non-public-API constructor.
class B { private class P { fun x() = 1 } ; inline fun f() { P() } }
