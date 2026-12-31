// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect fun x(): Int
@JvmName("nn") fun f() = System.getProperty("java.version").length > 0 && x() == 1
class T { companion object { @JvmStatic fun q() = 1 } }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun x() = 1
fun result(): String = f().toString()

fun box(): String = result().let { if (it == "true") "OK" else it }
