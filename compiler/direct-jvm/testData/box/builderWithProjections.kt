class Span<out T>(val item: T, val start: Int, val end: Int)
class Inv<T>(var item: T, val start: Int)
private fun result(): String {
    val a = listOf(Span("x", 1, 2), Span("y", 3, 5)); val b = listOf(Span(1, 2, 9))
    val c = listOf(Inv("x", 1)); val d = listOf(Inv(2, 4))
    val one = buildSet { add(0); (a + b).forEach { s -> add(s.start); add(s.end) } }
    val two = buildList { add(0); (c + d).forEach { s -> add(s.start.coerceIn(0, 3)) } }
    val three = buildList { (c + d).forEach { s -> add(s.item) } }
    val four = buildMap { (c + d).forEach { s -> put(s.start, s) } }
    return "$one $two $three ${four.keys}"
}

fun box(): String = result().let { if (it == "[0, 1, 2, 3, 5, 9] [0, 1, 3] [x, 2] [1, 4]") "OK" else it }
