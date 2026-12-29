// K2: unresolved reference 'length' on receiver of type 'Int'.
@file:OptIn(ExperimentalContracts::class)
import kotlin.contracts.*
fun f(x: Any?): Boolean { contract { returns(true) implies (x is String) }; return x is String }
fun box(): String { var a: Any? = "OK"; val ok = f(a); a = 1; if (ok) return a.length.toString(); return "no" }
