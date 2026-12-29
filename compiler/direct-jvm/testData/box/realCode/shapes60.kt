// FILE: a1.kt
package a1

fun h(x: Int) = buildMap { getOrPut("a") { mutableListOf() }.add(x) }
fun box() = if (h(1)["a"]!![0] == 1) "OK" else "no"

// FILE: a3.kt
package a3

fun h(x: Int, fs: List<String>) = buildMap { fs.forEach { c -> getOrPut(c) { mutableListOf() }.add(x) } }
fun box() = if (h(1, listOf("a"))["a"]!![0] == 1) "OK" else "no"

// FILE: a4.kt
package a4

fun h(x: Int) = buildMap { getOrPut("a" to 1) { mutableListOf<Int>() }.add(x) }
fun box() = if (h(1)["a" to 1]!![0] == 1) "OK" else "no"

// FILE: a5.kt
package a5

fun h(x: Int) = buildMap { getOrPut("a" to 1) { mutableListOf() }.add(x) }
fun box() = if (h(1)["a" to 1]!![0] == 1) "OK" else "no"

// FILE: a6.kt
package a6

fun h(x: Int) = buildMap { for (i in 1..2) { val l = getOrPut("a") { mutableListOf() }; l.add(x) } }
fun box() = if (h(1)["a"]!![1] == 1) "OK" else "no"

// FILE: a7.kt
package a7

fun h(x: Int, s: String?) = buildMap { put(s?.let { it.length }, 3) }
fun g(x: Int, s: String?) = buildMap { put(s?.let(String::length), 3) }
fun box() = if (h(1, null)[null] == 3 && g(1, "a")[1] == 3) "OK" else "no"

// FILE: a8.kt
package a8

fun h(x: Int) = buildList { add(listOf(x)); add(emptyList()) }
fun box() = if (h(1).size == 2) "OK" else "no"

// FILE: a9.kt
package a9

fun h(x: Int) = buildList { add(emptyList()); add(listOf(x)) }
fun box() = if (h(1).size == 2) "OK" else "no"

// FILE: b1.kt
package b1

fun f(b: Boolean, g: (String) -> List<Int>) = g("a").size
fun box() = if (f(true, if (true) { { emptyList() } } else { { listOf(it.length) } }) == 0) "OK" else "no"

// FILE: b2.kt
package b2

fun <T> f(b: T, g: (String) -> List<Int>) = g("a").size
fun box() = if (f(true, if (true) { { emptyList() } } else { { listOf(it.length) } }) == 0) "OK" else "no"

// FILE: b3.kt
package b3

fun <T> f(b: T, g: (T) -> List<T>) = g(b).size
fun box() = if (f(true, if (true) { { emptyList() } } else { { listOf(it) } }) == 0) "OK" else "no"

// FILE: b4.kt
package b4

fun <T> f(b: T, g: ((T) -> List<T>)?) = g!!(b).size
fun k(x: Boolean): Int = f(3, when { x -> { a -> listOf(a) } else -> null })
fun box() = if (k(true) == 1) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a7.box().let { if (it != "OK") return "a7: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    b1.box().let { if (it != "OK") return "b1: $it" }
    b2.box().let { if (it != "OK") return "b2: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    return "OK"
}
