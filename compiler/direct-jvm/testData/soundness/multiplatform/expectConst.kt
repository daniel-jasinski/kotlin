// K2: const 'val' must have an initializer.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class C { companion object { val x: Int; fun y(): Int } }
expect object O { const val z: Int }
fun f() = C.x + C.y() + C.Companion.y() + O.z

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C { actual companion object { actual const val x = 1; @JvmStatic actual fun y() = 2 } }
actual object O { actual const val z: Int = 100 }
fun box() = "${f()}"
