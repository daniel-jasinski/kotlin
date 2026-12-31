// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect interface D { sealed class L { object S : L; class C(x: String) : L }; companion object { var l: L } }
fun f() { D.l = D.L.C("a"); D.l = D.L.S }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual interface D { actual sealed class L { abstract val c: Int
 actual data object S : L() { override val c get() = 1 }
 actual class C actual constructor(x: String) : L() { override val c = x.length } }
 actual companion object { actual var l: L = L.S } }
fun result(): String { f(); return D.l.toString() }

fun box(): String = result().let { if (it == "S") "OK" else it }
