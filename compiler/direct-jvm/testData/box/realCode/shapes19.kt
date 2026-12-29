// FILE: d1.kt
package d1

@Deprecated("x", level = DeprecationLevel.HIDDEN) fun String.ga(n: Int, s: String): Boolean? = ga(n)
fun String.ga(n: Int): Boolean? = null
fun f() = "".ga(1)

// FILE: d2.kt
package d2

@Deprecated("x", ReplaceWith("y"), level = DeprecationLevel.ERROR) val String.pn: Int? get() = throw UnsupportedOperationException("x")
@Deprecated("x", ReplaceWith("y"), level = DeprecationLevel.ERROR) fun String.fn(a: String): Int? = throw UnsupportedOperationException("x")

// FILE: box.kt
fun box(): String {
    return "OK"
}
