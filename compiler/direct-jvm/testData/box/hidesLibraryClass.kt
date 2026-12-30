// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package lib

class Unmentioned { fun name() = "library" }
fun ok() = "K"

// MODULE: main(lib)
// FILE: main.kt
package lib

class Unmentioned { fun name() = "O" }

fun box(): String = Unmentioned().name() + ok()
