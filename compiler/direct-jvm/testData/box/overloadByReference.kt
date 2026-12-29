// WITH_STDLIB
import java.util.concurrent.Callable

fun many(x: Int): Sequence<Int> = sequenceOf(x, x)
fun many(x: String): List<Int> = listOf(x.length)

// The function with the most specific parameters wins, and of equals the one that is used as it is.
fun specific(x: Any) = "any"
fun specific(vararg x: Int) = "vararg"
fun plain(x: Int) = "plain"
fun plain(x: Int, y: Int = 1) = "default"
fun Any.extended() = "any"
fun String.extended() = "string"
class Member {
    fun pick(x: Any) = "any"
    fun pick(x: Int) = "int"
}

fun call(f: (Int) -> Any) = f(1)
fun ignored(x: Any) { last = "any" }
fun ignored(x: Int): Int { last = "int"; return x }
var last = ""
fun ignoring(f: (Int) -> Unit) = f(1)

// Of several callees one that ignores no result wins, and one with a function type before one with an interface.
fun any(f: (Int) -> Unit) = "unit"
fun any(f: Any) = "any"
fun arity(f: (Int) -> Unit) = "one"
fun arity(f: (Int, Int) -> Unit) = "two"
fun java(f: Runnable) = "runnable"
fun java(f: Callable<Int>) = "callable"
fun mixed(f: () -> Unit) = "unit"
fun mixed(f: Callable<Int>) = "callable"

fun one(x: Int) = x
fun two(x: Int, y: Int = 2) {}
fun result() = 1
fun nothing() {}

fun box(): String {
    check(listOf(1, 2).flatMap(::many) == listOf(1, 1, 2, 2))
    check(listOf("a", "bb").flatMap(::many) == listOf(1, 2))
    check(call(::specific) == "vararg")
    check(call(::plain) == "plain")
    check(call(Member()::pick) == "int")
    check(listOf("").map(String::extended) == listOf("string"))
    check(listOf(" a ").map(String::trim) == listOf("a"))
    ignoring(::ignored)
    check(last == "int")
    check(any(::one) == "any")
    check(arity(::two) == "two")
    check(java(::result) == "callable" && java(::nothing) == "runnable")
    check(mixed(::result) == "unit")
    check(sequenceOf(1, "a", listOf(2)).filterIsInstance<String>().toList() == listOf("a"))
    check(sequenceOf(1, "a", listOf(2)).filterIsInstance<List<*>>().toList() == listOf(listOf(2)))
    return "OK"
}
