// WITH_STDLIB
sealed interface Shape
class Circle(val r: Int) : Shape
class Square(val a: Int, val label: String?) : Shape
enum class Light { RED, GREEN }

fun size(s: Shape) = when (s) { is Circle if s.r > 1 -> s.r; is Circle -> 0; is Square if s.label != null -> s.label.length; is Square -> s.a }
fun other(x: Any) = when (x) { !is String -> 1; else if x.length > 1 -> 2; else -> x.length + 10 }
fun light(l: Light?, night: Boolean) = when (l) { Light.RED if night -> 1; null if night -> 2; Light.RED, Light.GREEN -> 3; null -> 4 }
fun text(s: String, b: Boolean) = when (s) { "a" if b -> 1; "a" -> 2; "b" -> 3; else -> 4 }
fun number(n: Int, b: Boolean) = when (n) { 1 if b -> 1; in 2..3 if b || n > 2 -> 2; 1 -> 3; else -> 4 }
fun flow(x: Any, y: Any?): Int { when (x) { is String if y is Int -> {}; else -> return -1 }; return x.length + y }

const val name = "n"
const val text = $$"$$name $name"

fun box(): String {
    check(listOf(Circle(2), Circle(1), Square(3, "four"), Square(3, null)).map { size(it) } == listOf(2, 0, 4, 3))
    check(listOf(1, "ab", "a").map { other(it) } == listOf(1, 2, 11))
    check(listOf(true, false).flatMap { b -> listOf(Light.RED, Light.GREEN, null).map { light(it, b) } } == listOf(1, 3, 2, 3, 3, 4))
    check(listOf(text("a", true), text("a", false), text("b", true), text("c", true)) == listOf(1, 2, 3, 4))
    check((1..4).map { number(it, false) } == listOf(3, 4, 2, 4) && number(1, true) == 1)
    check(flow("ab", 3) == 5 && flow(1, 1) == -1)
    check(text == "n \u0024name" && $$$"$${1}$$$name" == "\u0024\u0024{1}n")
    return "OK"
}
