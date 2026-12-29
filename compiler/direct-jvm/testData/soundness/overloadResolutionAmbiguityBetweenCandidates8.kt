// K2: overload resolution ambiguity between candidates:
fun of(x: Int): Sequence<Int> = sequenceOf(x)
fun of(x: Any): List<Int> = listOf(1)
fun f(l: List<Int>) { println(l.flatMap(::of)) }
