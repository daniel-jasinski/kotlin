// K2: unresolved reference 'A' on receiver of type 'Int'.
// FILE: a.kt
package a
enum class E { A }
// FILE: b.kt
import a.E
val E = 1
fun t() = E.A
