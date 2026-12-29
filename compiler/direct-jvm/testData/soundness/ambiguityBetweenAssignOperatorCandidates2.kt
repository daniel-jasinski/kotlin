// K2: ambiguity between assign operator candidates
open class A
operator fun <T> T.plus(x: (T) -> Int) = A()
operator fun <T> T.plusAssign(x: (Int) -> T) {}
fun t() { var a = A(); a += { x -> A() } }
