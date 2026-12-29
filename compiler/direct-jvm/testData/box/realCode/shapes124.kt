// FILE: a3.kt
package a3

fun make(): String = ""
val Any.x get() = 1
val r = ::make::x
fun box() = if (r.get() == 1) "OK" else "no"

// FILE: c5.kt
package c5

fun n(): String? = null
fun t() = java.util.concurrent.CompletableFuture.supplyAsync<String>(::n)

// FILE: d1.kt
package d1

fun s(x: String) {}
fun t() { s(java.util.Optional.ofNullable(null).get()) }

// FILE: d5.kt
package d5

fun t(m: java.util.LinkedHashMap<String, Int?>) { m.values.add(null); m.values.remove(1); for (v in m.values) println(v) }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    a3.box().let { if (it != "OK") return "a3: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    return "OK"
}
