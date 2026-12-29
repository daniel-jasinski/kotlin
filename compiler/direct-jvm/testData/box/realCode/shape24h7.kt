// FILE: a.kt
@file:OptIn(ExperimentalContracts::class)
import kotlin.contracts.*
fun f(x: Any?): String? { contract { returnsNotNull() implies (x is String); returns(null) implies (x == null) }; return x as? String }
fun box(): String { val a: Any? = "OK"; f(a) ?: return "n"; val b = f(a); if (b != null) return a.substring(0); return "no" }
