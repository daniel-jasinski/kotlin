// K2: ambiguity between assign operator candidates
open class A
operator fun A.plus(x: (String) -> Int) = A()
operator fun A.plusAssign(x: (Int) -> Int) {}
fun t() { var a = A(); a += { x -> x + 1 } }
