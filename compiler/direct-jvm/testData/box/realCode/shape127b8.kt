// FILE: a.kt
package a
class X { companion object { fun f() = "OK" } }
enum class E { A }
// FILE: b.kt
import a.X
val X = 1
fun box() = X.f()
