// FILE: a4.kt
package a4

inline fun <reified T> mm(): Class<T & Any> = T::class.java

// FILE: a6.kt
package a6

inline fun <reified T : CharSequence?> mm() = T::class.java
fun box() = if (mm<String?>() == String::class.java) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a6.box().let { if (it != "OK") return "a6: $it" }
    return "OK"
}
