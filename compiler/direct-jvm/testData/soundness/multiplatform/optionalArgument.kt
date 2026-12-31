// K2: no value passed for parameter 'name'.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
import kotlin.js.JsName
@JsName fun f() = 1

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
