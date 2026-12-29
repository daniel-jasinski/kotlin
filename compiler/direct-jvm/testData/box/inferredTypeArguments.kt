// WITH_STDLIB
class Two<T, D>(val a: T, val b: D)
inline fun <reified T, R> tagged(x: R): Pair<String?, R> = T::class.simpleName to x
inline fun <T, reified R> second(x: T, y: R): String? = R::class.simpleName

fun box(): String {
    val out = mutableListOf<String>()
    listOf(1, "a", "b").filterIsInstanceTo<String, _>(out).add("c")
    val list: List<Int> = ArrayList<_>()
    val results = "$out ${tagged<Int, _>("x")} ${second<Any, _>(1, "s")} ${Two<_, Any>(1, 2).a + 1} ${list.size} ${listOf<_>(1, 2).sum()}"
    return if (results == "[a, b, c] (Int, x) String 2 0 3") "OK" else results
}
