// K2: public-API inline function cannot access non-public-API property.
class A { private val Int.t: () -> Int get() = { this }
 inline fun test(p: Int): Int = p.t() }
