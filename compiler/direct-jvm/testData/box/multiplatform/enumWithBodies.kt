// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect enum class E { A; fun x(): Int; val nm: String }
fun f() = E.A.x() + E.A.ordinal + E.values().size + E.valueOf("A").ordinal

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual enum class E(actual val nm: String) { A("s") { override fun y() = 1 }; actual fun x() = y(); abstract fun y(): Int }
fun result(): String = f().toString()

fun box(): String = result().let { if (it == "2") "OK" else it }
