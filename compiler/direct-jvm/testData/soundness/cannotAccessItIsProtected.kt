// K2: cannot access 'fun copy(a: Int = ...): D': it is protected in 'D'.
@ConsistentCopyVisibility data class D protected constructor(val a: Int)
fun f(d: D) = d.copy(2)
