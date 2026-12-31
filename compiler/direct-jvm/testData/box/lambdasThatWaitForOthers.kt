class Lens<I : Any, O>(val get: (I) -> O, val set: (O, I) -> I, val schema: (Lens<I, *>) -> String)
class Ok(val text: String?) { fun copy(text: String?) = Ok(text) }

// Only the last lambda says what `I` is. The first two wait for it.
class Builder<T : Any>(val read: (String) -> (Ok) -> List<T>, val describe: Lens<Ok, *>.() -> String) {
    fun lens(drop: Boolean) = Lens(
        { read("a")(it).first() },
        { value, target ->
            when (drop) {
                true -> target.copy(text = null)
                else -> target.copy(text = value.toString())
            }
        },
        { describe(it) }
    )
}

fun <T> build(use: (T) -> Int, fill: MutableList<T>.() -> Unit): List<Int> = ArrayList<T>().apply(fill).map(use)
fun <T, R> chain(first: (T) -> R, fill: MutableList<T>.() -> Unit, last: (R) -> String): String = ArrayList<T>().apply(fill).map(first).map(last).joinToString()
fun <T> receiver(use: T.() -> Int, fill: MutableList<T>.() -> Unit): Int = ArrayList<T>().apply(fill).sumOf(use)

fun box(): String {
    val lens = Builder({ p -> { ok -> listOf(p + ok.text) } }) { "schema " + set.hashCode().let { "known" } }.lens(false)
    if (lens.get(Ok("x")) != "ax" || lens.set("v", Ok("x")).text != "v" || lens.schema(lens) != "schema known") return "lens"
    if (build({ it.length }) { add("a"); add("bcd") } != listOf(1, 3)) return "build"
    if (chain({ it.length + 1L }, { add("ab") }, { "$it ${it.plus(1)}" }) != "3 4") return "chain"
    if (receiver({ length }) { add("a"); add("bcd") } != 4) return "receiver"
    return "OK"
}
