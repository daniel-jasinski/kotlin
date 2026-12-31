// WITH_STDLIB
fun interface P { fun get(): String? }
class V(val value: String)
object B {
    operator fun invoke(p: () -> String) = "function"
    operator fun invoke(p: P) = "interface"
    operator fun invoke(p: String) = "text"
    object In { operator fun invoke(x: Int) = "in $x"; operator fun invoke(x: Int, y: Int) = this(x + y) }
}
fun java(a: Runnable) = "runnable"
fun java(b: () -> Any) = "any"
fun two(a: (Int) -> Int) = "one input"
fun two(a: (Int, Int) -> Int) = "two inputs"
fun <T> wide(a: T) = "T"
fun <T : Comparable<T>> wide(a: T) = "comparable"
fun one() = "1"
fun nothing() {}

fun box(): String {
    val v: V? = V("x")
    val got = listOf(
        B { "a" }, B(P { v?.value }), B(""), B.In(1), B.In(1, 2),
        java(::one), java { 1 }, two { it }, two { a, b -> a + b }, wide(1), wide(Any()),
    )
    val expected = listOf("function", "interface", "text", "in 1", "in 3", "any", "any", "one input", "two inputs", "comparable", "T")
    return if (got == expected) "OK" else "$got"
}
