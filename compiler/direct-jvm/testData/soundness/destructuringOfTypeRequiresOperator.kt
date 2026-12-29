// K2: destructuring of type 'K' requires operator function 'component1()'.
class K { @Deprecated("x", level = DeprecationLevel.HIDDEN) operator fun component1() = 1 }
fun f(k: K) { val (a) = k }
