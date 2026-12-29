// K2: ambiguity between assign operator candidates
open class A
operator fun A.plus(x: () -> Int) = A()
operator fun A.plusAssign(x: () -> String) {}
fun t() { var a = A(); a += { 1 } }
