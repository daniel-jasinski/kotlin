// K2: public-API inline function cannot access non-public-API constructor.
class O(val x: Int) { private class P; inline fun f(): Any = object { fun g() { P() } } }
