// FILE: a1.kt
package a1

inline fun <reified T : Any> f(x: T?) = x is T
inline fun <reified T : Any> g(x: T?) = if (x != null) f(x) else false
fun box() = if (g<String>("")) "OK" else "no"

// FILE: a2.kt
package a2

inline fun <reified T : Any> f(x: T?) = x is T
inline fun <reified T : Any> g(x: T?) = f(x)
fun box() = if (g<String>("")) "OK" else "no"

// FILE: a3.kt
package a3

inline fun <reified T : Any> f(x: T?) = x is T
inline fun <reified T : Any> g(x: T?) = f<T>(x)
fun box() = if (g<String>("")) "OK" else "no"

// FILE: a4.kt
package a4

inline fun <reified T : Any> f(x: T?) = x is T
inline fun <reified T : Any> g(x: T?) = if (x == null) false else f<T>(x)
fun box() = if (g<String>("")) "OK" else "no"

// FILE: a5.kt
package a5

inline fun <reified T : Any> f(x: T) = x is T
inline fun <reified T : Any> g(x: T?) = if (x == null) false else f(x)
fun box() = if (g<String>("")) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    return "OK"
}
