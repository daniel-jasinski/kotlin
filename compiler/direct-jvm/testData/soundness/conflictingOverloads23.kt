// K2: conflicting overloads:
fun main() { listOf(1).forEach { x -> fun x() = 2; println(x() + x); class x; println(x() != null) } }
