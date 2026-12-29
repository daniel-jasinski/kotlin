// FILE: a1.kt
package a1

interface A
class B : A { fun b() = true }
fun f(a: Long?) { (a as B).b(); a?.b() }
fun box(): String { try { f(null) } catch (e: NullPointerException) { return "OK" }; return "F" }

// FILE: a2.kt
package a2

class B { fun b() = true }
fun f(a: Long) { (a as B).b(); a.b() }
fun box(): String { try { f(1) } catch (e: ClassCastException) { return "OK" }; return "F" }

// FILE: a3.kt
package a3

class B { fun b() = true }
fun f(a: String) { (a as B).b(); a.b() }
fun box(): String { try { f("") } catch (e: ClassCastException) { return "OK" }; return "F" }

// FILE: a4.kt
package a4

class B { fun b() = true }
fun f(a: Int?) { (a as B).b(); a.b() }
fun box(): String { try { f(1) } catch (e: ClassCastException) { return "OK" }; return "F" }

// FILE: b3.kt
package b3

fun <T> bounded(vararg xs: T) = "OK"
fun box() = bounded<Nothing>()

// FILE: b4.kt
package b4

fun <T> bounded(vararg xs: T) = "OK"
fun box() = bounded<Nothing?>(null)

// FILE: b5.kt
package b5

fun <T> bounded(vararg xs: T) = "OK"
fun box() = bounded(null)

// FILE: e3.kt
package e3

fun f(size: Int): Int { var r: Int
 while (true) { r = 1; if (size == 0) break }
 return r }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    b3.box().let { if (it != "OK") return "b3: $it" }
    b4.box().let { if (it != "OK") return "b4: $it" }
    b5.box().let { if (it != "OK") return "b5: $it" }
    return "OK"
}
