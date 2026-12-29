// FILE: d8a.kt
package d8a

fun <T : Comparable<T>, C : MutableCollection<T>> into(x: List<T>, c: C): C = c
fun box(): String { into(listOf("a"), ArrayList()); return "OK" }

// FILE: d8b.kt
package d8b

fun <T : Comparable<T>, C : MutableCollection<T>> into(x: List<T>, c: C): C = c
fun box(): String { val z = into(listOf(1), HashSet()); return "OK" }

// FILE: d8c.kt
package d8c

fun <T : Comparable<T>, C : MutableCollection<T>> into(x: List<T>, c: C): C = c
fun box(): String { val z = into(listOf("a"), HashSet()); return "OK" }

// FILE: d8d.kt
package d8d

fun <T, C : MutableCollection<T>> into(x: List<T>, c: C): C = c
fun box(): String { val z = into(listOf(1), HashSet()); return "OK" }

// FILE: box.kt
fun box(): String {
    d8a.box().let { if (it != "OK") return "d8a: $it" }
    d8b.box().let { if (it != "OK") return "d8b: $it" }
    d8c.box().let { if (it != "OK") return "d8c: $it" }
    d8d.box().let { if (it != "OK") return "d8d: $it" }
    return "OK"
}
