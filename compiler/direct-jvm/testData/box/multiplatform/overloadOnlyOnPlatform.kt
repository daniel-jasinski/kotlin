// LANGUAGE: +MultiPlatformProjects
// The platform has a declaration that common code does not see. Its code keeps the meaning that it has without it.

// MODULE: common
// FILE: common.kt
package p
fun f(x: Any) = "any"
fun g() = f("s")

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
fun f(x: String) = "string"
fun result(): String = g() + f("s")

fun box(): String = result().let { if (it == "anystring") "OK" else it }
