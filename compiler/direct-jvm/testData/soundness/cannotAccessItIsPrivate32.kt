// K2: cannot access 'fun k(): Int': it is private in 'p.O.P'.
package p
import p.O.P.k
object O { fun g() = k(); object P { private fun k() = 2 } }
