// K2: public-API inline function cannot access non-public-API function.
class O(val x: Int) { internal fun h() = 1; inline fun f(): Any = object { fun g() = h() } }
