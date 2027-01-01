// WITH_STDLIB
// LANGUAGE: +NameBasedDestructuring, +DeprecateNameMismatchInShortDestructuringWithParentheses, +EnableNameBasedDestructuringShortForm
data class P(val x: String, val y: String)
class Q(val a: Int, val b: Int)
class M { val size = 3; operator fun component1() = 9 }
fun box(): String {
    val (y, x) = P("K", "O")
    val (b, a) = Q(1, 2)
    val (size) = M()
    val [c1] = M()
    val (q = x, _ = y) = P("1", "2")
    val r = listOf(P("K", "O")).map { (y, x) -> y + x }[0]
    var s = ""
    for ((x, y) in listOf(P("a", "b"))) s += x + y
    return if (b == 2 && a == 1 && size == 3 && c1 == 9 && q == "1" && r == "OK" && s == "ab") y + x else "$y$x$b$a$size$c1$q$r$s"
}
