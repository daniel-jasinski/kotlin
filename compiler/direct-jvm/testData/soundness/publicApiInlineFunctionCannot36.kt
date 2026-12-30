// K2: public-API inline function cannot access non-public-API property accessor.
class A { private var Int.t: Int
 get() = this * 3
 set(v) {}
 inline fun test(p: Int) { p.t = 3 } }
