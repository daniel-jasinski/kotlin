// WITH_STDLIB
// The names of local functions have to fit what the class file says about the classes in them.
fun one(x: Int) = x
class P { val p = 1; val held: (Int) -> Int = ::one }

fun reference(): Any = ::one
fun property(): Any = P::p
fun `with space`(): Any {
    fun `in-side`(): Any { return object {} }
    return `in-side`()
}
fun nested(): Any {
    fun first(): Any {
        fun second(): Any { return object {} }
        return second()
    }
    return first()
}
fun local(): Any { class `c d`; return `c d`() }
fun byDefault(x: Any = ::one) = x
suspend fun n() {}

private fun of(a: Any) = a.javaClass.enclosingMethod?.name ?: a.javaClass.enclosingClass?.simpleName

fun box(): String {
    val got = listOf(reference(), property(), `with space`(), nested(), local(), byDefault(), P().held).map(::of)
    val expected = listOf("reference", "property", "with_space\$in_side", "nested\$first\$second", "local", "byDefault\$default", "P")
    return if (got == expected) "OK" else "$got"
}
