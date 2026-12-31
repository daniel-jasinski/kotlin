// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class Lk() { fun lock(): Unit; fun newCondition(): Cd }
expect interface Cd { fun await(): Unit; fun signal(): Unit }
fun f(u: Lk) = u.newCondition()
inline fun <T> Lk.use(b: () -> T): T { lock(); return b() }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual typealias Lk = java.util.concurrent.locks.ReentrantLock
actual typealias Cd = java.util.concurrent.locks.Condition
fun result(): String = "${Lk().use { f(Lk()).javaClass.simpleName }}"

fun box(): String = result().let { if (it == "ConditionObject") "OK" else it }
