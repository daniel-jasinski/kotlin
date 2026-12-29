// K2: ambiguity between assign operator candidates
class A
operator fun A.plus(x: List<Int>) = A()
operator fun A.plusAssign(x: List<String>) {}
fun t() { var a = A(); a += listOf() }
