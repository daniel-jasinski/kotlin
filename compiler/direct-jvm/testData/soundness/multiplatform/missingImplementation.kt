// K2: class 'D' is not abstract and does not implement abstract member.
// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect interface I { fun a(): Int }
class D : I { override fun a() = 1 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual interface I { actual fun a(): Int; fun c(): Int }
