// An array for a named vararg is copied, with a star or without.
fun ints(vararg d: Int, c: Int = 1): IntArray { d[0] += c; return d }
fun <T> all(vararg d: T) = d
fun texts(first: Any, vararg d: String?) = "$first${d.size}"

fun box(): String {
    val a = intArrayOf(1, 2)
    val s = arrayOf("x")
    val results = "${ints(d = a)[0]} ${ints(d = a, 3)[0]} ${ints(d = *a, c = 5)[0]} ${a[0]} ${all(d = s) === s} " +
        "${texts(first = 1, "a", null)} ${texts(first = 1, "a", *arrayOf("b"), null)}"
    return if (results == "2 4 6 1 false 12 13") "OK" else results
}
