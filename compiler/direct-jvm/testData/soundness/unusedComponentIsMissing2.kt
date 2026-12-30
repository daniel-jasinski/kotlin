// K2: destructuring of type 'Pair<Int, Int>' requires operator function 'component3()'.
fun main() { listOf(1 to 2).forEach { (_, _, _) -> println("x") } }
