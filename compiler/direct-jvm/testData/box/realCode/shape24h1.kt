// FILE: a.kt
@file:OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
import kotlin.contracts.*
inline fun on(b: Boolean, f: () -> Unit) { contract { b holdsIn f; callsInPlace(f, InvocationKind.AT_MOST_ONCE) }; if (b) f() }
fun later(b: Boolean, f: () -> Unit) { contract { b holdsIn f }; if (b) f() }
fun box(): String { val a: Any? = "OK"; var r = ""; on(a is String) { r = a.substring(0) }; later(a != null) { r = r + a.hashCode().toString().drop(9) }; return r }
