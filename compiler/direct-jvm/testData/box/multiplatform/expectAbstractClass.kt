// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect abstract class Rd() { abstract fun rd(b: ByteArray, o: Int): Int; open fun close(): Unit }
class My : Rd() { override fun rd(b: ByteArray, o: Int) = b.size + o; override fun close() { super.close() } }
fun f(): Int { val m = My(); m.close(); return m.rd(ByteArray(3), 1) }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual abstract class Rd { actual abstract fun rd(b: ByteArray, o: Int): Int; actual open fun close() {}; fun more() = 1 }
fun result(): String = "${f()}"

fun box(): String = result().let { if (it == "4") "OK" else it }
