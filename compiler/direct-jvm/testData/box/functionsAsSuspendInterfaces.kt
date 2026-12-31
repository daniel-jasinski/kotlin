import kotlin.coroutines.*

fun interface Su { suspend fun s(x: Int): Int }
fun take(s: Su) = s
fun one(f: (Int) -> Int): Su = take(f)
fun two(f: (Int) -> Int): Su = Su(f)
fun three(f: suspend (Int) -> Int): Su = Su(f)
fun inc(x: Int) = x + 1
fun four(): Su = Su(::inc)
fun five(): Su = take(::inc)
fun interface Ge<T> { suspend fun g(x: T): T }
fun <T> ge(g: Ge<T>, x: T): suspend () -> T = { g.g(x) }
class Fu : (Int) -> Int { override fun invoke(p1: Int) = p1 * 7 }
suspend fun sus(x: Int) = x + 100
fun go(b: suspend () -> Any?) { b.startCoroutine(Continuation(EmptyCoroutineContext) { println(it) }) }
class M(val f: (Int) -> Int) { fun m(s: Su, t: Su) = s to t }
fun interface Un { suspend fun u() }
fun un(u: Un) = u

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    val f: (Int) -> Int = { it * 2 }
    go { one(f).s(4) }
    go { two(f).s(5) }
    go { three(f).s(6) }
    go { four().s(7) }
    go { five().s(8) }
    go { ge(f, 9)() }
    go { ge(Ge(f), 10)() }
    println(one(f) == one(f))
    println(one(f) == two(f))
    println(two(f) == two(f))
    println(four() == four())
    println(four() == five())
    println(one(f).hashCode() == two(f).hashCode())
    println(three(f) == two(f))
    println(three(f) == three(f))
    go { take(Fu()).s(3) }
    go { Su(::sus).s(1) }
    go { take(::sus).s(1) }
    val m = M(f)
    go { m.m(m.f, f).first.s(20) }
    val u: () -> Unit = { println("u") }
    go { un(u).u() }
    go { Un(u).u() }
    val expected = listOf(
        "Success(8)",
        "Success(10)",
        "Success(12)",
        "Success(8)",
        "Success(9)",
        "Success(18)",
        "Success(20)",
        "true",
        "true",
        "true",
        "true",
        "true",
        "true",
        "true",
        "false",
        "Success(21)",
        "Success(101)",
        "Success(101)",
        "Success(40)",
        "u",
        "Success(kotlin.Unit)",
        "u",
        "Success(kotlin.Unit)",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
