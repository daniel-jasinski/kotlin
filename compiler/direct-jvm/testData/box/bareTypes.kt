// WITH_STDLIB
sealed class Result<out T, out E> {
    class Ok<T>(val value: T) : Result<T, Nothing>()
    class Bad<E>(val error: E) : Result<Nothing, E>()
}

fun <T : Any> read(r: Result<T, String>): T { if (r is Result.Ok) return r.value; throw IllegalStateException((r as Result.Bad).error) }
fun describe(r: Result<Int, String>): String = when (r) { is Result.Ok -> "ok ${r.value + 1}"; is Result.Bad -> r.error.uppercase() }
fun first(c: Collection<String>): Int = if (c is List) c[0].length else if (c !is Set) -1 else c.first().length + 10
fun change(c: Collection<String>?) = (c as? MutableList)?.apply { add("z") }?.size
fun java(m: Map<String, Int>) = if (m is LinkedHashMap) m.getValue("a") else 0

fun box(): String {
    check(describe(Result.Ok(1)) == "ok 2" && describe(Result.Bad("no")) == "NO" && read(Result.Ok(5)) == 5)
    check(first(listOf("ab")) == 2 && first(setOf("abc")) == 13 && first(ArrayDeque(listOf("a"))) == 1)
    check(change(mutableListOf("a")) == 2 && change(null) == null && change(setOf("a")) == null)
    val m = LinkedHashMap<String, Int>()
    m["a"] = 4
    check(java(m) == 4 && java(emptyMap()) == 0)
    return "OK"
}
