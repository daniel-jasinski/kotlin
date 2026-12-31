// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect annotation class An()
expect annotation class Av(val x: Int)
@An class Q { @Av(3) fun f() = 1 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual annotation class An
@Retention(AnnotationRetention.RUNTIME) actual annotation class Av(actual val x: Int)
fun result(): String = Q::class.java.getMethod("f").annotations.size.toString() + Q().f()

fun box(): String = result().let { if (it == "11") "OK" else it }
