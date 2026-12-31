// LANGUAGE: +MultiPlatformProjects
// The platform has a declaration that common code does not see. Its code keeps the meaning that it has without it.

// MODULE: common
// FILE: common.kt
package p
expect class C() { fun m(x: Any): String }
fun g() = C().m("s")

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C { actual fun m(x: Any) = "any"; fun m(x: String) = "string" }
fun result(): String = g() + C().m("s")

fun box(): String = result().let { if (it == "anystring") "OK" else it }
