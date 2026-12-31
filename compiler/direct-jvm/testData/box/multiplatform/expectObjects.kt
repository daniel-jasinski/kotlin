// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect object Ob { val k: Int; fun f(): Int }
expect class Fin { fun f(): Int }
expect class WithC { companion object { fun make(): WithC } fun v(): Int }
expect fun <T : Comparable<T>> List<T>.top(): T?
expect var g: Int
expect val String.len: Int
fun use() = Ob.k + Ob.f() + WithC.make().v() + listOf(3, 9).top()!! + "abc".len
fun upd() { g = 5; g += 2 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual object Ob { actual val k = 1; actual fun f() = 2 }
actual object Fin { actual fun f() = 2 }
actual class WithC { actual companion object { actual fun make() = WithC() } actual fun v() = 7 }
actual fun <T : Comparable<T>> List<T>.top(): T? = maxOrNull()
actual var g: Int = 0
actual val String.len: Int get() = length
fun result(): String { upd(); return "${use()} $g" }

fun box(): String = result().let { if (it == "22 7") "OK" else it }
