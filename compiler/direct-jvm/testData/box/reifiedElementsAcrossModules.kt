// MODULE: lib
// FILE: lib.kt
fun <X> all(vararg x: X) = x
inline fun <reified T> nested(x: T): Array<Array<T>> = Array(1) { Array(1) { x } }
inline fun <reified T> none() = arrayOf<Array<T>>()
inline fun <reified T> empty() = emptyArray<Array<T>>()
inline fun <reified T> nulls() = arrayOfNulls<Array<T>>(2)
inline fun <reified T> deep() = arrayOf<Array<Array<out T>?>>()
inline fun <reified T> omitted() = all<T>()
inline fun <reified T> omittedArrays() = all<Array<T>>()
inline fun <reified T> given(x: Array<T>) = all(x)
inline fun <reified T> joined(x: Array<T>) = arrayOf(*arrayOf(x), x)
inline fun <reified T> later() = { arrayOf<Array<T>>() }
inline fun <reified T> inObject() = object : () -> Any { override fun invoke(): Any = arrayOfNulls<Array<T>>(1) }
inline fun <reified T> twice(x: T) = nested(arrayOf(x))

// MODULE: main(lib)
// FILE: main.kt
fun shape(x: Any): String = x.javaClass.simpleName

inline fun <reified A> through(x: A) = nested(x)

fun box(): String {
    val a: Array<Array<String>> = nested("a")
    val shapes = listOf(
        shape(a), shape(nested(1)), shape(nested(intArrayOf(1))), shape(none<String>()), shape(empty<String>()),
        shape(nulls<Long>()), shape(deep<String>()), shape(omitted<String>()), shape(omittedArrays<String>()),
        shape(given(arrayOf("x"))), shape(joined(arrayOf("x"))), shape(later<String>()()), shape(inObject<String>()()),
        shape(twice("a")), shape(through("a")), shape(nested(listOf("a"))),
    )
    val expected = listOf(
        "String[][]", "Integer[][]", "int[][][]", "String[][]", "String[][]",
        "Long[][]", "String[][][]", "String[]", "String[][]",
        "String[][]", "String[][]", "String[][]", "String[][]",
        "String[][][]", "String[][]", "List[][]",
    )
    if (shapes != expected) return shapes.toString()
    return if (a[0][0] == "a") "OK" else a[0][0]
}
