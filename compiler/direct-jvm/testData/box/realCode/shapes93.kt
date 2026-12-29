// FILE: a1.kt
package a1

fun f(x: Any?, y: String) { if (x === y) { x.length } }

// FILE: a2.kt
package a2

enum class E { A; fun g() {} }
fun f(x: Any?) { if (x === E.A) { x.g() } }

// FILE: a3.kt
package a3

object O { fun g() {} }
fun f(x: Any?) { if (x === O) { x.g() } }

// FILE: a4.kt
package a4

fun f(x: Any?) { if (x === "a") { x.hashCode() } }

// FILE: a5.kt
package a5

class C { fun g() {} }
fun f(x: Any?, y: C) { if (x === y) { x.g() } }

// FILE: a8.kt
package a8

open class C { fun g() {} }
fun f(x: Any?, y: C) { if (x === y) { x.g() } }

// FILE: a9.kt
package a9

interface C { fun g() {} }
fun f(x: Any?, y: C) { if (x === y) { x.g() } }

// FILE: b1.kt
package b1

fun f(x: CharSequence?, y: String) { if (x === y) { x.length } }

// FILE: b2.kt
package b2

fun f(x: Any?, y: List<String>) { if (x === y) { x.size } }

// FILE: b6.kt
package b6

data class C(val g: Int)
fun f(x: Any?, y: C) { if (x === y) { x.g } }

// FILE: b7.kt
package b7

class C(val g: Int) { override fun equals(other: Any?) = true }
fun f(x: Any?, y: C) { if (x === y) { x.g } }

// FILE: c2.kt
package c2

fun <T : CharSequence> f(x: Any?, y: T) { if (x === y) { x.length } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
