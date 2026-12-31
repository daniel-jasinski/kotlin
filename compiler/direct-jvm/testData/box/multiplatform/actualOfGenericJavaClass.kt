// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class AR<T>(v: T) { fun get(): T; fun set(v: T): Unit }
fun f(): Int { val r = AR("abc"); r.set("de"); return r.get().length }
fun g() = AR(listOf(1)).get()

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class AR<T> actual constructor(v: T) : java.util.concurrent.atomic.AtomicReference<T>(v)
fun result(): String = "${f()}${g()}"

fun box(): String = result().let { if (it == "2[1]") "OK" else it }
