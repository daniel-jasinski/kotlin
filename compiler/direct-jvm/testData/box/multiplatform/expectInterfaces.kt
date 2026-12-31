// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect interface I { fun a(): Int; fun b(): Int }
expect abstract class Ab() : I { abstract fun q(): Int; open fun o(): Int }
class X(val i: I) : I by i
abstract class Y : Ab() { override fun q() = 2 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual interface I { actual fun a(): Int; actual fun b(): Int }
actual abstract class Ab actual constructor() : I { actual abstract fun q(): Int; actual open fun o() = 1 }
class Z : Y() { override fun a() = 3; override fun b() = 4 }
fun result(): String = "${X(Z()).a()}${Z().q()}${Z().o()}"

fun box(): String = result().let { if (it == "321") "OK" else it }
