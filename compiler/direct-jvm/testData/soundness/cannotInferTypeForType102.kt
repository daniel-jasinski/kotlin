// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun main() { println(listOf(1 to 2).map { (a, b) -> val b = b + 1; a + b }); println(listOf(1).map { x -> val x = x + 5; { x -> val y = x; val x = y * 2; x }(x) }); listOf(3).forEach { val it = it + 1; println(it) } }
