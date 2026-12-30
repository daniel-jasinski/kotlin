// K2: operator call 'component2()' returns 'Int', but 'String' is expected.
fun main() { val (a, _: String) = Pair(1, 2); println(a) }
