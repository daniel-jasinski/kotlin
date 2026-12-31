// K2: cannot access 'fun map(x: Int): Int': it is private in 'p.R.Companion'.
package p
import p.R.Companion.map
class R { fun f() = map(1); companion object { private fun map(x: Int) = x; fun map(y: String) = 2 } }
fun g() = map(1)
