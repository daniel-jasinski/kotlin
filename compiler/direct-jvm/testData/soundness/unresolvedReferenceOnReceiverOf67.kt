// K2: unresolved reference 'length' on receiver of type 'Any?'.
@file:OptIn(ExperimentalContracts::class, ExperimentalExtendedContracts::class)
import kotlin.contracts.*
inline fun on(b: Boolean, f: () -> Unit) { contract { b holdsIn f; callsInPlace(f, InvocationKind.AT_MOST_ONCE) }; if (b) f() }
fun g(a: Any?) { on(a is String) { }; a.length }
