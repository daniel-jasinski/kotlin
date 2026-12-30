// K2: cannot access 'fun component2(): Int': it is private in 'P'.
class P { operator fun component1() = 1; private operator fun component2() = 3; operator fun component3() = 4 }
fun main() { val (_, _, c) = P(); println(c) }
