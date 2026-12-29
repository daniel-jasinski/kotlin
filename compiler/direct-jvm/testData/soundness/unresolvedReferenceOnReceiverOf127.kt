// K2: unresolved reference 'Y' on receiver of type 'Int'.
// FILE: a.kt
package a
class X { class Y }
// FILE: b.kt
import a.X
val X = 1
fun box(): String { X.Y(); return "OK" }
