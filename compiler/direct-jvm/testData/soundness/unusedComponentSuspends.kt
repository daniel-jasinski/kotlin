// K2: suspend function 'suspend fun component2(): Int' can only be called from a coroutine or another suspend function.
class P { operator fun component1() = 1; suspend operator fun component2() = 3; operator fun component3() = 4 }
fun main() { val (_, _, c) = P(); println(c) }
