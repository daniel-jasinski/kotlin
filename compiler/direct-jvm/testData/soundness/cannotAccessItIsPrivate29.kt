// K2: cannot access 'fun copy(a: Int = ...): C': it is private in 'C'.
@ConsistentCopyVisibility data class C private constructor(val a: Int) { companion object { fun mk() = C(1) } }
fun t() = C.mk().copy(a = 2)
