// A reference beside other arguments of a type parameter does not wait for them to say what the type is.

fun f(x: Int) = x
fun g(x: String) = x

class A {
    val p = 1
    fun m() = 2
}

fun box(): String {
    val withText = listOf("", ::f)
    if (withText.size != 2) return "Fail 1"
    if (listOf(::f, ::g).map { it.name } != listOf("f", "g")) return "Fail 2"
    val any: List<Any> = listOf(1, A::p, A::m)
    if (any.size != 3) return "Fail 3"
    if (listOf(A::p, A::m).map { it(A()) } != listOf(1, 2)) return "Fail 4"
    if (mapOf("a" to ::f)["a"]!!(3) != 3) return "Fail 5"
    if (arrayOf(::f, null)[0]!!(4) != 4) return "Fail 6"
    if (setOf(::f, ::f).size != 1) return "Fail 7"
    if (listOf({ x: Int -> x + 5 }, ::f).map { it(1) } != listOf(6, 1)) return "Fail 8"
    return "OK"
}
