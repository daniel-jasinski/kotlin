// K2: conflicting declarations:
fun main() { println(listOf(1).map { x -> val x = 1; val x = 2; x }) }
