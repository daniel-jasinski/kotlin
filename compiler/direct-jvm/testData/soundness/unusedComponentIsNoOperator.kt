// K2: 'operator' modifier is required on 'fun component2(): Int' defined in 'P'.
class P { operator fun component1() = 1; fun component2() = 3; operator fun component3() = 4 }
fun main() { val (_, _, c) = P(); println(c) }
