// K2: cannot access 'val m: Int': it is private in 'p.R.Companion'.
package p
import p.R.Companion.m
class R { companion object { private val m = 1; private fun k() = 2 } }
fun f() = m
