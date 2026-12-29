// FILE: a5.kt
package a5

fun t(m: HashMap<String, Int>): Int { for ((k, v) in m) { k.length; v + 1 }; for (e in m.entries) e.key.length + e.value; return m.keys.first().length + m.values.first() }
fun box() = "OK"

// FILE: a11.kt
package a11

fun t(m: java.util.AbstractMap<String, Int>) { m.keys.add(null) }

// FILE: a12.kt
package a12

fun t(m: HashMap<String, Int>) { m.entries.add(java.util.AbstractMap.SimpleEntry(null, 1)) }

// FILE: a13.kt
package a13

fun t(m: java.util.Hashtable<String, Int>) { m.keys.add(null) }

// FILE: c2.kt
package c2

fun t(j: java.math.BigDecimal) = j.toInt() + j.toLong() + j.intValueExact()
fun box() = "OK"

// FILE: d5.kt
package d5

class W { class E { companion object { val x = 1 } }; companion object { val E = "" } }
fun t() = W.E.x

// FILE: d7.kt
package d7

class W { class E { companion object { val x = 1 } }; companion object { fun E() = 1 } }
fun t() = W.E()

// FILE: f5.kt
package f5

fun n(): String? = null
fun t(o: java.util.Optional<String>) = o.orElseGet(::n)

// FILE: box.kt
fun box(): String {
    a5.box().let { if (it != "OK") return "a5: $it" }
    c2.box().let { if (it != "OK") return "c2: $it" }
    return "OK"
}
