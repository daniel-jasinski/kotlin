// WITH_STDLIB
import java.util.*
import java.lang.*

// The classes of the language win over those that a star import brings.
fun list(): List<String> = listOf("a")
fun map(): Map<String, Int> = mapOf("a" to 1)
fun text(s: String): Int = s.length
fun count(i: Iterable<Int>): Int { var n = 0; for (x in i) n += x; return n }
fun tree() = TreeMap<String, Int>().also { it["b"] = 2 }
fun builder(): StringBuilder = StringBuilder("x")

fun box(): String {
    check(list()[0] == "a" && map().getValue("a") == 1 && text("abc") == 3)
    check(count(listOf(1, 2)) == 3 && tree().firstKey() == "b")
    check(builder().append(1).toString() == "x1")
    check(Math.max(1, 2) == 2)
    return "OK"
}
