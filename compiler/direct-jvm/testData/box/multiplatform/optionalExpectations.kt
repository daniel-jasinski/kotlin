// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
import kotlin.js.JsName
import kotlin.native.concurrent.ThreadLocal
import kotlin.js.JsExport
import kotlin.js.ExperimentalJsExport
@JsName("ff") fun f(@Suppress("a") x: Int) = x
@ThreadLocal val q = 3
@ThreadLocal object K { @JsName("zz") fun z() = 1; var o: Int = 1 @JsName("ss") set }
@OptIn(ExperimentalJsExport::class) @JsExport class Z(@JsName("i") val i: Int) { @JsExport.Ignore fun k() = 1; @JsName("two") constructor() : this(1) }
expect class W() { @JsName("u") fun u(): Int }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
import kotlin.js.JsName
actual class W { actual fun u() = 1 }
fun result(): String = "${f(q)}${K.z()}${W().u()}${Z().i}"

fun box(): String = result().let { if (it == "3111") "OK" else it }
