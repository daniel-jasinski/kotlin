// K2: redeclaration.
// LANGUAGE: +MultiPlatformProjects

// MODULE: a
// FILE: a.kt
package p
class Z

// MODULE: jvm()()(a)
// FILE: jvm.kt
package p
class Z
