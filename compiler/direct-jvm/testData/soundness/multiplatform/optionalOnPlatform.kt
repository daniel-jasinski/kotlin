// K2: declaration annotated with '@OptionalExpectation' can only be used in common module sources.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
import kotlin.js.JsName
@JsName("ff") fun f(x: Int) = x
