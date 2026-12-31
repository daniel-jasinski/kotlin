// K2: this annotation is not applicable to target.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
import kotlin.js.JsName
@JsName("ff") class A { @JsName("a") val x get() = 1; val y @JsName("s") get() = 1 }
fun f(@JsName("a") x: Int) = 1

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
