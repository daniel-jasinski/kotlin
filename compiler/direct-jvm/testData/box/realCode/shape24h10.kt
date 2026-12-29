// FILE: a.kt
@file:OptIn(ExperimentalContracts::class)
import kotlin.contracts.*
fun f(x: Any?): Boolean { contract { returns(true) implies (x is String) }; return x is String }
fun box(): String { val a: Any? = "OK"; return when { !f(a) -> "no"; else -> a.substring(0) } }
fun g(a: Any?) { while (!f(a)) { }; a.length }
fun h(l: List<Any?>) = l.filter { f(it) && it.length > 1 }
