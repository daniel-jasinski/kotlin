// K2: public-API inline function cannot access non-public-API object.
class B { private class P { companion object { val x = 1 } } ; inline fun f() { P.x } }
