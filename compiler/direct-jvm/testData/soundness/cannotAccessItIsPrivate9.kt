// K2: cannot access 'fun copy(a: Int = ...): D': it is private in 'D'.
import kotlin.ConsistentCopyVisibility as V
@V data class D private constructor(val a: Int)
fun f(d: D) = d.copy(2)
